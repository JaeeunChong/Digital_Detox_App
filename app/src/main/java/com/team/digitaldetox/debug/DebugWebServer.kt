package com.team.digitaldetox.debug

import android.content.Context
import android.content.pm.ApplicationInfo
import com.team.digitaldetox.feature.world.LandStage
import com.team.digitaldetox.feature.world.ResidentKind
import com.team.digitaldetox.feature.world.ResidentStock
import com.team.digitaldetox.feature.world.VillageProgress
import com.team.digitaldetox.feature.world.VillageRegion
import com.team.digitaldetox.feature.world.VillageState
import com.team.digitaldetox.feature.world.VillageStore
import com.team.digitaldetox.feature.world.HouseDetoxTimerState
import android.os.Handler
import android.os.Looper
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import com.team.digitaldetox.feature.world.affinityNeededForLevel
import com.team.digitaldetox.feature.world.withNextLand
import com.team.digitaldetox.feature.activity.ActivityDependencies
import com.team.digitaldetox.feature.activity.model.MissionOutcome
import com.team.digitaldetox.feature.activity.model.MissionType
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStream
import java.net.ServerSocket
import java.net.InetAddress
import java.net.Socket
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

/**
 * 디버그 빌드 전용 로컬 웹 개발자 대시보드 서버.
 *
 * 맥북 웹 브라우저(http://localhost:8080)에서 에뮬레이터/기기의 OFFON 앱 데이터를
 * 실시간으로 조회하고 조작(레벨·경험치·나뭇잎·마을 땅 단계·주민 선물)할 수 있습니다.
 */
object DebugWebServer {
    private const val PORT = 8080

    @Volatile
    private var isRunning = false
    private var serverSocket: ServerSocket? = null

    fun startIfNotRunning(context: Context) {
        val isDebuggable = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        android.util.Log.d("DebugWebServer", "startIfNotRunning called, isDebuggable=$isDebuggable, isRunning=$isRunning")
        if (!isDebuggable) return
        if (isRunning) return
        synchronized(this) {
            if (isRunning) return
            isRunning = true
            val appContext = context.applicationContext
            Thread({
                runServer(appContext)
            }, "OFFON-DebugWebServer").apply { isDaemon = true }.start()
        }
    }

    private fun runServer(context: Context) {
        try {
            // The debug API changes real app data. Do not expose it to the LAN.
            val server = ServerSocket(PORT, 16, InetAddress.getByName("127.0.0.1"))
            serverSocket = server
            android.util.Log.d("DebugWebServer", "Web Dashboard Server running on port $PORT")
            while (isRunning && !server.isClosed) {
                val client = server.accept()
                Thread { handleClient(client, context) }.start()
            }
        } catch (e: Exception) {
            android.util.Log.e("DebugWebServer", "Error in runServer", e)
        } finally {
            isRunning = false
        }
    }

    private fun handleClient(socket: Socket, context: Context) {
        socket.use { client ->
            try {
                val reader = BufferedReader(InputStreamReader(client.getInputStream(), StandardCharsets.UTF_8))
                val out = client.getOutputStream()

                val requestLine = reader.readLine() ?: return
                val parts = requestLine.split(" ")
                if (parts.size < 2) return
                val method = parts[0]
                val path = parts[1]

                var contentLength = 0
                var hasDevHeader = false
                var line: String?
                while (reader.readLine().also { line = it } != null && line!!.isNotBlank()) {
                    if (line!!.lowercase().startsWith("content-length:")) {
                        contentLength = line!!.substring(15).trim().toIntOrNull() ?: 0
                    }
                    if (line!!.equals("X-OFFON-DEV: 1", ignoreCase = true)) hasDevHeader = true
                }

                var body = ""
                if (method == "POST" && contentLength > 0) {
                    val charBuffer = CharArray(contentLength)
                    var read = 0
                    while (read < contentLength) {
                        val r = reader.read(charBuffer, read, contentLength - read)
                        if (r <= 0) break
                        read += r
                    }
                    body = String(charBuffer, 0, read)
                }

                when {
                    method == "GET" && (path == "/" || path == "/index.html") -> {
                        sendResponse(out, "200 OK", "text/html; charset=utf-8", getHtmlPage())
                    }
                    method == "GET" && path == "/api/status" -> {
                        val json = getStatusJson(context)
                        sendResponse(out, "200 OK", "application/json; charset=utf-8", json)
                    }
                    method == "POST" && path == "/api/action" -> {
                        if (!hasDevHeader) {
                            sendResponse(out, "403 Forbidden", "application/json; charset=utf-8",
                                """{"success":false,"error":"local_dashboard_only"}""")
                        } else {
                            val resultJson = handleAction(context, body)
                            sendResponse(out, "200 OK", "application/json; charset=utf-8", resultJson)
                        }
                    }
                    else -> {
                        sendResponse(out, "404 Not Found", "text/plain", "Not Found")
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    private fun sendResponse(out: OutputStream, status: String, contentType: String, content: String) {
        val bytes = content.toByteArray(StandardCharsets.UTF_8)
        val header = "HTTP/1.1 $status\r\n" +
                "Content-Type: $contentType\r\n" +
                "Content-Length: ${bytes.size}\r\n" +
                "Connection: close\r\n\r\n"
        out.write(header.toByteArray(StandardCharsets.UTF_8))
        out.write(bytes)
        out.flush()
    }

    private fun parseParams(body: String): Map<String, String> {
        if (body.isBlank()) return emptyMap()
        return body.split("&").mapNotNull { pair ->
            val idx = pair.indexOf("=")
            if (idx > 0) {
                val key = URLDecoder.decode(pair.substring(0, idx), "UTF-8")
                val value = URLDecoder.decode(pair.substring(idx + 1), "UTF-8")
                key to value
            } else null
        }.toMap()
    }

    private fun getStatusJson(context: Context): String {
        val store = VillageStore(context)
        val village = store.load() ?: VillageState(VillageProgress.Start, VillageRegion.Start, 0)
        val stock = store.loadResidentStock()
        val actualMissions = actualMissionCounts(context)
        val missionTest = DebugMissionOverrides(context)
        val shownToday = missionTest.todayOverride() ?: actualMissions.today
        val shownTotal = missionTest.totalOverride() ?: actualMissions.total
        val p = village.progress
        val detox = HouseDetoxTimerState.shared(context)

        val landsJson = village.lands.mapIndexed { idx, land ->
            """{
                "index": $idx,
                "name": "${escapeJson(land.name)}",
                "isUnlocked": ${land.isUnlocked},
                "stage": "${land.stage.name}",
                "stageLabel": "${escapeJson(land.stage.label)}",
                "residentSlots": ${land.residentSlots}
            }""".trimIndent()
        }.joinToString(",")

        return """{
            "progress": {
                "level": ${p.level},
                "affinity": ${p.affinity},
                "affinityToNextLevel": ${p.affinityToNextLevel},
                "leaves": ${p.leaves}
            },
            "lands": [$landsJson],
            "stock": {
                "bird": ${stock.count(ResidentKind.Bird)},
                "rabbit": ${stock.count(ResidentKind.Rabbit)},
                "squirrel": ${stock.count(ResidentKind.Squirrel)}
            },
            "detox": {
                "active": ${detox.sessionActive},
                "running": ${detox.isRunning},
                "paused": ${detox.isPaused},
                "remainingMillis": ${detox.remainingMillis},
                "remainingText": "${escapeJson(detox.displayTime())}",
                "pauseRemaining": "${escapeJson(detox.displayPauseRemaining())}",
                "lastEarned": ${detox.lastRewardLeaves},
                "canMonitorApps": ${detox.canMonitorApps},
                "lastInfo": "${escapeJson(detox.info)}",
                "completionSerial": ${detox.completionSerial}
            },
            "missions": {
                "today": $shownToday,
                "total": $shownTotal,
                "actualToday": ${actualMissions.today},
                "actualTotal": ${actualMissions.total},
                "todayOverridden": ${missionTest.todayOverride() != null},
                "totalOverridden": ${missionTest.totalOverride() != null}
            }
        }""".trimIndent()
    }

    private data class MissionCounts(val today: Int, val total: Int)

    private fun actualMissionCounts(context: Context): MissionCounts {
        val today = LocalDate.now()
        val completed = ActivityDependencies.get(context).repository.completions()
            .distinctBy { it.completionId }
            .filter { it.outcome == MissionOutcome.SUCCESS && it.type != MissionType.STEPS }
        val dayCount = completed.count { completion ->
            Instant.ofEpochMilli(completion.completedAtMillis)
                .atZone(ZoneId.systemDefault()).toLocalDate() == today
        }
        return MissionCounts(today = dayCount, total = completed.size)
    }

    private fun handleAction(context: Context, body: String): String {
        val params = parseParams(body)
        val action = params["action"] ?: ""
        val store = VillageStore(context)

        when (action) {
            "advance_detox_time" -> {
                val minutes = params["minutes"]?.toIntOrNull()
                    ?: return """{"success":false,"error":"invalid_minutes"}"""
                if (minutes !in 1..1440) return """{"success":false,"error":"invalid_minutes"}"""
                // Compose timer state must be mutated on the Android main thread.
                val latch = CountDownLatch(1)
                var changed = false
                Handler(Looper.getMainLooper()).post {
                    try { changed = HouseDetoxTimerState.shared(context).debugAdvanceMinutes(minutes) }
                    finally { latch.countDown() }
                }
                if (!latch.await(5, TimeUnit.SECONDS)) return """{"success":false,"error":"timeout"}"""
                if (!changed) return """{"success":false,"error":"timer_not_active_or_permission"}"""
            }
            "set_progress" -> {
                val level = params["level"]?.toIntOrNull()?.coerceAtLeast(1) ?: 1
                val maxAff = (affinityNeededForLevel(level) - 1).coerceAtLeast(0)
                val affinity = params["affinity"]?.toIntOrNull()?.coerceIn(0, maxAff) ?: 0
                val leaves = params["leaves"]?.toIntOrNull()?.coerceAtLeast(0) ?: 0
                val newProgress = VillageProgress(level = level, affinity = affinity, leaves = leaves)
                store.update { it.copy(progress = newProgress) }
            }
            "add_affinity" -> {
                val amount = params["amount"]?.toIntOrNull()?.coerceAtLeast(0) ?: 0
                store.update { it.copy(progress = it.progress.addAffinity(amount)) }
            }
            "add_leaves" -> {
                val amount = params["amount"]?.toIntOrNull() ?: 0
                store.update {
                    val cur = it.progress.leaves
                    val next = (cur.toLong() + amount).coerceIn(0, Int.MAX_VALUE.toLong()).toInt()
                    it.copy(progress = it.progress.copy(leaves = next))
                }
            }
            "update_land" -> {
                val index = params["index"]?.toIntOrNull() ?: 0
                val isUnlocked = params["isUnlocked"]?.toBoolean() ?: true
                val stageName = params["stage"] ?: "GOOD"
                val stage = LandStage.entries.firstOrNull { it.name == stageName } ?: LandStage.GOOD
                val village = store.load()
                if (village != null && index in village.lands.indices) {
                    val mutable = village.lands.toMutableList()
                    mutable[index] = mutable[index].copy(isUnlocked = isUnlocked, stage = stage)
                    val updated = village.copy(lands = mutable.withNextLand())
                    store.save(updated)
                }
            }
            "add_land" -> {
                val village = store.load()
                if (village != null) {
                    val nextNum = village.lands.size
                    val mutable = village.lands.toMutableList()
                    if (mutable.isNotEmpty() && !mutable.last().isUnlocked) {
                        mutable[mutable.lastIndex] = mutable.last().copy(isUnlocked = true, stage = LandStage.BARREN)
                    } else {
                        mutable.add(VillageRegion.newLand(nextNum).copy(isUnlocked = true, stage = LandStage.BARREN))
                    }
                    val updated = village.copy(lands = mutable.withNextLand())
                    store.save(updated)
                }
            }
            "set_mission_override" -> {
                val value = params["value"]?.toIntOrNull()
                    ?: return """{"success":false,"error":"invalid_value"}"""
                val test = DebugMissionOverrides(context)
                when (params["scope"]) {
                    "today" -> test.setToday(value)
                    "total" -> test.setTotal(value)
                    else -> return """{"success":false,"error":"invalid_scope"}"""
                }
            }
            "add_mission_override" -> {
                val amount = params["amount"]?.toIntOrNull()
                    ?: return """{"success":false,"error":"invalid_amount"}"""
                val test = DebugMissionOverrides(context)
                val actual = actualMissionCounts(context)
                when (params["scope"]) {
                    "today" -> test.setToday(((test.todayOverride() ?: actual.today).toLong() + amount)
                        .coerceIn(0, DebugMissionOverrides.MAX_TEST_COUNT.toLong()).toInt())
                    "total" -> test.setTotal(((test.totalOverride() ?: actual.total).toLong() + amount)
                        .coerceIn(0, DebugMissionOverrides.MAX_TEST_COUNT.toLong()).toInt())
                    else -> return """{"success":false,"error":"invalid_scope"}"""
                }
            }
            "reset_mission_override" -> {
                val test = DebugMissionOverrides(context)
                when (params["scope"]) {
                    "today" -> test.resetToday()
                    "total" -> test.resetTotal()
                    "all" -> { test.resetToday(); test.resetTotal() }
                    else -> return """{"success":false,"error":"invalid_scope"}"""
                }
            }
            "set_resident_stock" -> {
                val stock = store.loadResidentStock()
                val bird = params["bird"]?.toIntOrNull()?.coerceIn(0, 3) ?: stock.count(ResidentKind.Bird)
                val rabbit = params["rabbit"]?.toIntOrNull()?.coerceIn(0, 3) ?: stock.count(ResidentKind.Rabbit)
                val squirrel = params["squirrel"]?.toIntOrNull()?.coerceIn(0, 3) ?: stock.count(ResidentKind.Squirrel)
                val newReady = mapOf(
                    ResidentKind.Bird to bird,
                    ResidentKind.Rabbit to rabbit,
                    ResidentKind.Squirrel to squirrel
                ).filterValues { it > 0 }
                store.saveResidentStock(stock.copy(ready = newReady))
            }
        }

        val statusJson = getStatusJson(context)
        return """{"success": true, "status": $statusJson}"""
    }

    private fun escapeJson(str: String): String =
        str.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r")

    private fun getHtmlPage(): String {
        return """
<!DOCTYPE html>
<html lang="ko">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width, initial-scale=1.0">
<title>OFFON 개발자 대시보드</title>
<style>
  :root {
    --bg: #F4F6F8;
    --card-bg: #FFFFFF;
    --primary: #5C7CFA;
    --primary-hover: #4C6EF5;
    --success: #37B24D;
    --warning: #F59F00;
    --text: #212529;
    --subtext: #495057;
    --border: #DEE2E6;
  }
  body {
    font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
    background: var(--bg);
    color: var(--text);
    margin: 0; padding: 20px;
  }
  .container { max-width: 900px; margin: 0 auto; }
  .header { display: flex; justify-content: space-between; align-items: center; margin-bottom: 20px; }
  .title { font-size: 24px; font-weight: 800; color: #1C7ED6; display: flex; align-items: center; gap: 8px; }
  .badge { background: #E7F5FF; color: #1C7ED6; padding: 4px 10px; border-radius: 12px; font-size: 13px; font-weight: 600; }
  .card { background: var(--card-bg); border-radius: 12px; padding: 20px; margin-bottom: 20px; box-shadow: 0 2px 8px rgba(0,0,0,0.05); border: 1px solid var(--border); }
  .card-title { font-size: 18px; font-weight: 700; margin-bottom: 16px; display: flex; align-items: center; justify-content: space-between; }
  .grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(200px, 1fr)); gap: 16px; }
  .stat-box { background: #F8F9FA; border-radius: 8px; padding: 14px; border: 1px solid #E9ECEF; text-align: center; }
  .stat-val { font-size: 26px; font-weight: 800; color: var(--primary); margin-top: 4px; }
  .stat-lbl { font-size: 13px; color: var(--subtext); font-weight: 600; }
  .progress-bar { height: 10px; background: #E9ECEF; border-radius: 5px; overflow: hidden; margin-top: 8px; }
  .progress-fill { height: 100%; background: var(--primary); transition: width 0.3s ease; }
  .btn { background: var(--primary); color: white; border: none; padding: 8px 16px; border-radius: 6px; font-size: 14px; font-weight: 600; cursor: pointer; transition: background 0.2s; }
  .btn:hover { background: var(--primary-hover); }
  .btn-success { background: var(--success); }
  .btn-warning { background: var(--warning); }
  .btn-group { display: flex; gap: 8px; flex-wrap: wrap; margin-top: 10px; }
  .form-row { display: flex; gap: 12px; align-items: center; margin-bottom: 12px; flex-wrap: wrap; }
  .form-group { display: flex; flex-direction: column; gap: 4px; }
  label { font-size: 13px; font-weight: 600; color: var(--subtext); }
  input, select { padding: 8px 12px; border: 1px solid var(--border); border-radius: 6px; font-size: 14px; }
  table { width: 100%; border-collapse: collapse; margin-top: 10px; }
  th, td { text-align: left; padding: 10px; border-bottom: 1px solid var(--border); }
  th { font-size: 13px; color: var(--subtext); background: #F8F9FA; }
  .toast { position: fixed; bottom: 20px; right: 20px; background: #343A40; color: white; padding: 12px 20px; border-radius: 8px; font-weight: 600; display: none; opacity: 0; transition: opacity 0.3s; z-index: 1000; }
</style>
</head>
<body>
<div class="container">
  <div class="header">
    <div class="title">🍃 OFFON Web Dev Dashboard <span class="badge">DEBUG MODE</span></div>
    <div><button class="btn" onclick="fetchStatus()">🔄 새로고침</button></div>
  </div>

  <!-- Status Summary -->
  <div class="card">
    <div class="card-title">📊 실시간 앱 데이터 상태</div>
    <div class="grid">
      <div class="stat-box">
        <div class="stat-lbl">현재 레벨</div>
        <div class="stat-val" id="val-level">Lv. 1</div>
      </div>
      <div class="stat-box">
        <div class="stat-lbl">누적 경험치 (Affinity)</div>
        <div class="stat-val" id="val-affinity">0 / 100</div>
        <div class="progress-bar"><div class="progress-fill" id="val-affinity-bar" style="width: 0%"></div></div>
      </div>
      <div class="stat-box">
        <div class="stat-lbl">보유 나뭇잎 (Currency)</div>
        <div class="stat-val" id="val-leaves">0</div>
      </div>
    </div>
  </div>

  <!-- Economy Control -->
  <div class="card">
    <div class="card-title">💰 재화 & 레벨/경험치 조작</div>

    <div style="margin-bottom: 16px;">
      <label>빠른 수치 추가:</label>
      <div class="btn-group">
        <button class="btn btn-success" onclick="postAction('add_affinity', {amount: 100})">+100 Exp</button>
        <button class="btn btn-success" onclick="postAction('add_affinity', {amount: 500})">+500 Exp</button>
        <button class="btn btn-success" onclick="postAction('add_affinity', {amount: 2000})">+2,000 Exp</button>
        <button class="btn btn-warning" onclick="postAction('add_leaves', {amount: 1000})">+1,000 나뭇잎</button>
        <button class="btn btn-warning" onclick="postAction('add_leaves', {amount: 5000})">+5,000 나뭇잎</button>
        <button class="btn btn-warning" onclick="postAction('add_leaves', {amount: 50000})">+50,000 나뭇잎</button>
      </div>
    </div>

    <hr style="border: none; border-top: 1px solid var(--border); margin: 16px 0;">

    <form onsubmit="event.preventDefault(); setProgress();">
      <div class="form-row">
        <div class="form-group">
          <label>레벨 (Level)</label>
          <input type="number" id="input-level" min="1" value="1" style="width: 90px;">
        </div>
        <div class="form-group">
          <label>경험치 (Affinity)</label>
          <input type="number" id="input-affinity" min="0" value="0" style="width: 120px;">
        </div>
        <div class="form-group">
          <label>나뭇잎 (Leaves)</label>
          <input type="number" id="input-leaves" min="0" value="0" style="width: 130px;">
        </div>
        <div class="form-group" style="justify-content: flex-end;">
          <button type="submit" class="btn">수치 직접 변경 저장</button>
        </div>
      </div>
    </form>
  </div>

  <!-- Land & Growth Stage Control -->
  <div class="card">
    <div class="card-title">
      🏡 마을 지역 해금 & 성장 단계 (Land & Stages)
      <button class="btn" onclick="postAction('add_land', {})">+ 새 땅 추가</button>
    </div>
    <table>
      <thead>
        <tr>
          <th>지역 번호 / 이름</th>
          <th>해금 상태</th>
          <th>성장 단계 (Stage)</th>
          <th>주민 슬롯</th>
          <th>작업</th>
        </tr>
      </thead>
      <tbody id="land-table-body">
        <tr><td colspan="5">불러오는 중...</td></tr>
      </tbody>
    </table>
  </div>

  <!-- Mission test counts; never modifies actual completion history or mission rewards. -->
  <div class="card">
    <div class="card-title">✅ 미션 완료 개수 테스트</div>
    <p style="font-size:13px;color:var(--subtext);margin-top:0;">
      디버그 전용 수치입니다. 실제 미션 기록·나뭇잎·경험치 보상은 변경하지 않습니다.
      누적 수치는 업적 도감의 10/50/100회 조건과 빨간 점 테스트에 반영됩니다.
    </p>
    <div class="grid">
      <div class="stat-box" style="text-align:left;">
        <div class="stat-lbl">오늘 완료한 미션 <small id="mission-today-mode"></small></div>
        <div class="stat-val" id="mission-today-display">0</div>
        <small id="mission-today-actual">실제 기록 0개</small>
        <div class="form-row" style="margin-top:10px;">
          <input type="number" id="mission-today-input" min="0" max="1000000" value="0" style="width:100px;">
          <button class="btn" onclick="setMissionOverride('today')">설정</button>
        </div>
        <div class="btn-group">
          <button class="btn btn-success" onclick="addMissionOverride('today',1)">+1</button>
          <button class="btn btn-success" onclick="addMissionOverride('today',5)">+5</button>
          <button class="btn btn-success" onclick="addMissionOverride('today',10)">+10</button>
          <button class="btn" onclick="resetMissionOverride('today')">초기화</button>
        </div>
      </div>
      <div class="stat-box" style="text-align:left;">
        <div class="stat-lbl">누적 완료한 미션 <small id="mission-total-mode"></small></div>
        <div class="stat-val" id="mission-total-display">0</div>
        <small id="mission-total-actual">실제 기록 0개</small>
        <div class="form-row" style="margin-top:10px;">
          <input type="number" id="mission-total-input" min="0" max="1000000" value="0" style="width:100px;">
          <button class="btn" onclick="setMissionOverride('total')">설정</button>
        </div>
        <div class="btn-group">
          <button class="btn btn-success" onclick="addMissionOverride('total',1)">+1</button>
          <button class="btn btn-success" onclick="addMissionOverride('total',5)">+5</button>
          <button class="btn btn-success" onclick="addMissionOverride('total',10)">+10</button>
          <button class="btn" onclick="resetMissionOverride('total')">초기화</button>
        </div>
      </div>
    </div>
    <div class="btn-group"><button class="btn btn-warning" onclick="resetMissionOverride('all')">미션 테스트 수치 전체 초기화</button></div>
  </div>

  <!-- Detox test clock: advances the virtual session elapsed time, not the device clock. -->
  <div class="card">
    <div class="card-title">⏱️ 디톡스 시간 흐름 테스트 <span class="badge">DEBUG ONLY</span></div>
    <p style="font-size:13px;color:var(--subtext);margin-top:0">기기 시계를 바꾸지 않고 실행 중인 디톡스 세션의 경과 시간만 앞당깁니다. 실제 보상·일일 한도가 적용됩니다.</p>
    <div class="grid" style="margin-bottom:14px">
      <div class="stat-box"><div class="stat-lbl">타이머 상태</div><div class="stat-val" id="detox-mode" style="font-size:20px">미실행</div></div>
      <div class="stat-box"><div class="stat-lbl">남은 시간</div><div class="stat-val" id="detox-remaining" style="font-size:20px">00:00:00</div></div>
      <div class="stat-box"><div class="stat-lbl">최근 지급 나뭇잎</div><div class="stat-val" id="detox-reward" style="font-size:20px">0</div></div>
    </div>
    <p id="detox-monitor-status" style="font-size:12px;color:var(--subtext)">앱 사용 감지 권한 확인 중...</p>
    <div class="btn-group">
      <button class="btn" onclick="advanceDetox(1)">+1분 흐름</button>
      <button class="btn" onclick="advanceDetox(5)">+5분 흐름</button>
      <button class="btn" onclick="advanceDetox(10)">+10분 흐름</button>
      <button class="btn btn-success" onclick="advanceDetox(30)">+30분 흐름</button>
    </div>
    <div class="form-row" style="margin-top:12px">
      <input type="number" id="detox-custom-minutes" min="1" max="1440" value="15" style="width:100px">
      <button class="btn" onclick="advanceDetox(Number(document.getElementById('detox-custom-minutes').value))">직접 입력(분) 흐름</button>
    </div>
    <p style="font-size:12px;color:#9C5547">먼저 Android 앱에서 디톡스 타이머를 시작하세요. 10분 미만 인정 집중은 나뭇잎 0개입니다.</p>
  </div>

  <!-- Resident Gift Ready Control -->
  <div class="card">
    <div class="card-title">🎁 주민 선물 수령 가능 상태 (Gift Stock)</div>
    <div class="grid">
      <div class="stat-box">
        <div class="stat-lbl">🐦 새 (나뭇잎)</div>
        <div class="form-row" style="justify-content: center; margin-top: 8px;">
          <select id="stock-bird">
            <option value="0">0개 (대기 없음)</option>
            <option value="1">1개</option>
            <option value="2">2개</option>
            <option value="3">3개 (최대)</option>
          </select>
        </div>
      </div>
      <div class="stat-box">
        <div class="stat-lbl">🐰 토끼 (경험치)</div>
        <div class="form-row" style="justify-content: center; margin-top: 8px;">
          <select id="stock-rabbit">
            <option value="0">0개 (대기 없음)</option>
            <option value="1">1개</option>
            <option value="2">2개</option>
            <option value="3">3개 (최대)</option>
          </select>
        </div>
      </div>
      <div class="stat-box">
        <div class="stat-lbl">🐿️ 다람쥐 (선물 상자)</div>
        <div class="form-row" style="justify-content: center; margin-top: 8px;">
          <select id="stock-squirrel">
            <option value="0">0개 (대기 없음)</option>
            <option value="1">1개</option>
            <option value="2">2개</option>
            <option value="3">3개 (최대)</option>
          </select>
        </div>
      </div>
    </div>
    <div style="margin-top: 16px; text-align: right;">
      <button class="btn" onclick="setResidentStock()">선물 수령 상태 저장</button>
    </div>
  </div>
</div>

<div class="toast" id="toast">변경 사항이 반영되었습니다.</div>

<script>
async function fetchStatus() {
  try {
    const res = await fetch('/api/status');
    const data = await res.json();
    renderStatus(data);
  } catch (e) {
    console.error('Failed to fetch status:', e);
  }
}

function renderStatus(data) {
  const p = data.progress;
  document.getElementById('val-level').innerText = 'Lv. ' + p.level;
  document.getElementById('val-affinity').innerText = p.affinity + ' / ' + p.affinityToNextLevel;
  const pct = Math.min(100, Math.floor((p.affinity / p.affinityToNextLevel) * 100));
  document.getElementById('val-affinity-bar').style.width = pct + '%';
  document.getElementById('val-leaves').innerText = p.leaves.toLocaleString();

  document.getElementById('input-level').value = p.level;
  document.getElementById('input-affinity').value = p.affinity;
  document.getElementById('input-leaves').value = p.leaves;

  // House detox debug clock
  if (data.detox) {
    const d = data.detox;
    document.getElementById('detox-mode').innerText = d.running ? '집중 중' : (d.paused ? '일시정지' : '미실행');
    document.getElementById('detox-remaining').innerText = d.paused ? d.pauseRemaining : d.remainingText;
    document.getElementById('detox-reward').innerText = Number(d.lastEarned).toLocaleString();
    const monitor = document.getElementById('detox-monitor-status');
    monitor.innerText = d.canMonitorApps ? '미허용 앱 감지: 사용 정보 접근 허용됨' : '주의: 사용 정보 접근 권한 없음 · Android 설정에서 허용 필요';
    monitor.style.color = d.canMonitorApps ? '#36834A' : '#B34E40';
  }

  // Lands
  const tbody = document.getElementById('land-table-body');
  tbody.innerHTML = '';
  data.lands.forEach((l) => {
    const tr = document.createElement('tr');
    tr.innerHTML = `
      <td><strong>Region ${'$'}{l.index}</strong>: ${'$'}{l.name}</td>
      <td>
        <input type="checkbox" id="land-unlocked-${'$'}{l.index}" ${'$'}{l.isUnlocked ? 'checked' : ''}>
        <label for="land-unlocked-${'$'}{l.index}">${'$'}{l.isUnlocked ? '해금됨' : '잠김'}</label>
      </td>
      <td>
        <select id="land-stage-${'$'}{l.index}">
          <option value="BARREN" ${'$'}{l.stage === 'BARREN' ? 'selected' : ''}>BARREN (황폐한 땅)</option>
          <option value="NORMAL" ${'$'}{l.stage === 'NORMAL' ? 'selected' : ''}>NORMAL (들판)</option>
          <option value="GOOD" ${'$'}{l.stage === 'GOOD' ? 'selected' : ''}>GOOD (꽃밭)</option>
        </select>
      </td>
      <td>${'$'}{l.residentSlots} 명</td>
      <td>
        <button class="btn" style="padding: 4px 10px; font-size: 12px;" onclick="saveLand(${'$'}{l.index})">저장</button>
      </td>
    `;
    tbody.appendChild(tr);
  });

  // Mission counts (the actual history is never edited)
  if (data.missions) {
    const m = data.missions;
    for (const key of ['today','total']) {
      document.getElementById('mission-' + key + '-display').innerText = m[key].toLocaleString();
      document.getElementById('mission-' + key + '-actual').innerText =
        '실제 기록 ' + m[key === 'today' ? 'actualToday' : 'actualTotal'] + '개';
      document.getElementById('mission-' + key + '-mode').innerText =
        m[key === 'today' ? 'todayOverridden' : 'totalOverridden'] ? '(테스트 적용)' : '(실제 기준)';
      if (document.activeElement !== document.getElementById('mission-' + key + '-input')) {
        document.getElementById('mission-' + key + '-input').value = m[key];
      }
    }
  }

  // Resident stock
  if (data.stock) {
    document.getElementById('stock-bird').value = data.stock.bird || 0;
    document.getElementById('stock-rabbit').value = data.stock.rabbit || 0;
    document.getElementById('stock-squirrel').value = data.stock.squirrel || 0;
  }
}

async function postAction(action, params = {}) {
  const body = new URLSearchParams({ action, ...params }).toString();
  try {
    const res = await fetch('/api/action', {
      method: 'POST',
      headers: { 'Content-Type': 'application/x-www-form-urlencoded', 'X-OFFON-DEV': '1' },
      body: body
    });
    const data = await res.json();
    if (data.success) {
      showToast('성공적으로 변경되었습니다.');
      renderStatus(data.status);
    } else {
      showToast('실행 실패: ' + (data.error || '알 수 없는 오류'));
    }
  } catch (e) {
    showToast('오류 발생: ' + e.message);
  }
}

function setMissionOverride(scope) {
  const value = Number(document.getElementById('mission-' + scope + '-input').value);
  if (!Number.isSafeInteger(value) || value < 0 || value > 1000000) {
    showToast('0~1,000,000 사이의 정수를 입력해 주세요.');
    return;
  }
  postAction('set_mission_override', {scope, value});
}

function addMissionOverride(scope, amount) {
  postAction('add_mission_override', {scope, amount});
}

function resetMissionOverride(scope) {
  postAction('reset_mission_override', {scope});
}

function advanceDetox(minutes) {
  if (!Number.isInteger(minutes) || minutes < 1 || minutes > 1440) {
    showToast('1~1440분 사이로 입력해 주세요.'); return;
  }
  postAction('advance_detox_time', { minutes });
}

function setProgress() {
  const level = document.getElementById('input-level').value;
  const affinity = document.getElementById('input-affinity').value;
  const leaves = document.getElementById('input-leaves').value;
  postAction('set_progress', { level, affinity, leaves });
}

function saveLand(index) {
  const isUnlocked = document.getElementById('land-unlocked-' + index).checked;
  const stage = document.getElementById('land-stage-' + index).value;
  postAction('update_land', { index, isUnlocked, stage });
}

function setResidentStock() {
  const bird = document.getElementById('stock-bird').value;
  const rabbit = document.getElementById('stock-rabbit').value;
  const squirrel = document.getElementById('stock-squirrel').value;
  postAction('set_resident_stock', { bird, rabbit, squirrel });
}

function showToast(msg) {
  const t = document.getElementById('toast');
  t.innerText = msg;
  t.style.display = 'block';
  t.style.opacity = '1';
  setTimeout(() => {
    t.style.opacity = '0';
    setTimeout(() => { t.style.display = 'none'; }, 300);
  }, 2000);
}

fetchStatus();
setInterval(fetchStatus, 3000);
</script>
</body>
</html>
        """.trimIndent()
    }
}
