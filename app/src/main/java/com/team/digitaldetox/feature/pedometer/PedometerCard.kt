
package com.team.digitaldetox.feature.pedometer

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.net.Uri
import android.os.Build
import android.provider.Settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

import com.team.digitaldetox.R
import java.util.Locale

private val Brown = Color(0xFF694126)
private val Cream = Color(0xFFFFEBD2)
private val Paper = Color(0xFFFFF7E8)
private val ForestGreen = Color(0xFF78AC4B)
private val LightGreen = Color(0xFFE7F2D0)
private val BorderBrown = Color(0xFFC49A72)

// Android 10 이상에서는 신체 활동 권한 확인
private fun hasActivityPermission(
    context: Context
): Boolean {
    return Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
            context.checkSelfPermission(
                Manifest.permission.ACTIVITY_RECOGNITION
            ) == PackageManager.PERMISSION_GRANTED
}

@Composable
fun PedometerScreen(
    onBack: () -> Unit
) {
    val context = LocalContext.current

    val sensorManager = remember(context) {
        context.getSystemService(
            Context.SENSOR_SERVICE
        ) as SensorManager
    }

    val stepSensor = remember(sensorManager) {
        sensorManager.getDefaultSensor(
            Sensor.TYPE_STEP_COUNTER
        )
    }

    var permissionGranted by remember {
        mutableStateOf(hasActivityPermission(context))
    }

    var permissionRequested by rememberSaveable {
        mutableStateOf(false)
    }

    // 센서 최초 수신값을 시작점으로 사용
    var baseline by remember {
        mutableStateOf<Float?>(null)
    }

    var steps by remember {
        mutableIntStateOf(0)
    }

    var sensorListening by remember {
        mutableStateOf(false)
    }

    // Android 시스템 권한 요청
    val permissionLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission()
        ) { granted ->
            permissionRequested = true
            permissionGranted = granted
        }

    // 휴대폰 앱 설정에서 돌아오면 권한 상태 갱신
    val settingsLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.StartActivityForResult()
        ) {
            permissionGranted =
                hasActivityPermission(context)
        }

    // 권한이 있으면 걸음 센서 연결
    DisposableEffect(
        permissionGranted,
        stepSensor,
        sensorManager
    ) {
        if (!permissionGranted || stepSensor == null) {
            sensorListening = false

            onDispose { }
        } else {
            val listener = object : SensorEventListener {

                override fun onSensorChanged(
                    event: SensorEvent
                ) {
                    if (
                        event.sensor.type !=
                        Sensor.TYPE_STEP_COUNTER
                    ) {
                        return
                    }

                    val currentValue = event.values[0]
                    val startValue = baseline

                    if (
                        startValue == null ||
                        currentValue < startValue
                    ) {
                        // 처음 측정했거나 휴대폰 재부팅 후
                        baseline = currentValue
                        steps = 0
                    } else {
                        steps = (
                                currentValue - startValue
                                ).toInt().coerceAtLeast(0)
                    }
                }

                override fun onAccuracyChanged(
                    sensor: Sensor?,
                    accuracy: Int
                ) {
                    // 별도 처리 없음
                }
            }

            val registered = try {
                sensorManager.registerListener(
                    listener,
                    stepSensor,
                    SensorManager.SENSOR_DELAY_NORMAL
                )
            } catch (_: SecurityException) {
                false
            }

            sensorListening = registered

            onDispose {
                if (registered) {
                    sensorManager.unregisterListener(
                        listener
                    )
                }
                sensorListening = false
            }
        }
    }

    val goal = 1000
    val progress = (
            steps.toFloat() / goal
            ).coerceIn(0f, 1f)

    val status = when {
        stepSensor == null -> "센서 미지원"
        !permissionGranted -> "권한 필요"
        !sensorListening -> "센서 연결 확인"
        baseline == null -> "센서 대기 중"
        else -> "측정 중"
    }

    val isReady =
        stepSensor != null && permissionGranted

    Box(
        modifier = Modifier.fillMaxSize()
    ) {
        // 기존 OFF:ON 배경
        Image(
            painter = painterResource(
                R.drawable.village_background
            ),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xD9F8EEDC))
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(
                    horizontal = 20.dp,
                    vertical = 18.dp
                ),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 상단 뒤로가기
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(Cream)
                        .border(
                            2.dp,
                            Brown,
                            RoundedCornerShape(10.dp)
                        )
                        .clickable(onClick = onBack)
                        .padding(
                            horizontal = 13.dp,
                            vertical = 8.dp
                        )
                ) {
                    Text(
                        text = "〈",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Black,
                        color = Brown
                    )
                }

                Spacer(Modifier.width(13.dp))

                Text(
                    text = "나의 걸음 기록",
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Black,
                    color = Brown
                )
            }

            Spacer(Modifier.height(22.dp))

            // 메인 만보기 패널
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp)
                    .clip(RoundedCornerShape(23.dp))
                    .background(Cream)
                    .border(
                        3.dp,
                        Brown,
                        RoundedCornerShape(23.dp)
                    )
                    .padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement =
                        Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "🌿 나의 작은 산책",
                        fontSize = 16.sp,
                        color = Brown,
                        fontWeight = FontWeight.Black
                    )

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50.dp))
                            .background(
                                if (isReady) LightGreen
                                else Color(0xFFEDE0D0)
                            )
                            .padding(
                                horizontal = 10.dp,
                                vertical = 6.dp
                            )
                    ) {
                        Text(
                            text = "● $status",
                            fontSize = 11.sp,
                            color = if (isReady) {
                                Color(0xFF548D36)
                            } else {
                                Color(0xFF997B63)
                            },
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(Modifier.height(18.dp))

                Image(
                    painter = painterResource(
                        R.drawable.icon_tree
                    ),
                    contentDescription = null,
                    modifier = Modifier.size(88.dp),
                    contentScale = ContentScale.Fit
                )

                Spacer(Modifier.height(12.dp))

                Text(
                    text = if (isReady) {
                        String.format(
                            Locale.KOREA,
                            "%,d",
                            steps
                        )
                    } else {
                        "—"
                    },
                    fontSize = 49.sp,
                    fontWeight = FontWeight.Black,
                    color = Brown
                )

                Text(
                    text = "걸음",
                    fontSize = 17.sp,
                    color = Color(0xFF94775D),
                    fontWeight = FontWeight.Bold
                )

                Spacer(Modifier.height(6.dp))

                Text(
                    text = "현재 테스트 화면에서 측정한 걸음 수",
                    fontSize = 12.sp,
                    color = Color(0xFF987E67),
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(28.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement =
                        Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "테스트 목표 1,000걸음",
                        color = Brown,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Text(
                        text = "${(progress * 100).toInt()}%",
                        color = Brown,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(Modifier.height(9.dp))

                // 진행률 표시
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(13.dp)
                        .clip(RoundedCornerShape(50.dp))
                        .background(Color(0xFFE1D3BC))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(50.dp))
                            .background(ForestGreen)
                    )
                }

                Spacer(Modifier.height(15.dp))

                Text(
                    text = if (
                        steps >= goal && isReady
                    ) {
                        "좋아요! 테스트 목표를 달성했어요."
                    } else {
                        "휴대폰을 가지고 걸어보세요!"
                    },
                    fontSize = 13.sp,
                    color = Brown,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(Modifier.height(17.dp))

            // 권한 상태별 UI
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Paper)
                    .border(
                        2.dp,
                        BorderBrown,
                        RoundedCornerShape(20.dp)
                    )
                    .padding(18.dp),
                horizontalAlignment = Alignment.Start
            ) {
                Text(
                    text = "🔐 신체 활동 권한",
                    fontSize = 17.sp,
                    color = Brown,
                    fontWeight = FontWeight.Black
                )

                Spacer(Modifier.height(10.dp))

                when {
                    // 기기에 걸음 센서가 없는 경우
                    stepSensor == null -> {
                        Text(
                            text = "이 기기에서는 걸음 수 센서를 사용할 수 없어요.",
                            fontSize = 13.sp,
                            lineHeight = 20.sp,
                            color = Brown
                        )

                        Spacer(Modifier.height(7.dp))

                        Text(
                            text = "다른 Android 휴대폰에서 테스트해 주세요.",
                            fontSize = 12.sp,
                            color = Color(0xFF987E67)
                        )
                    }

                    // 신체 활동 권한이 없는 경우
                    !permissionGranted -> {
                        Text(
                            text = "걸음 수를 측정하려면 신체 활동 권한이 필요해요.",
                            fontSize = 13.sp,
                            lineHeight = 20.sp,
                            color = Brown
                        )

                        Spacer(Modifier.height(8.dp))

                        Text(
                            text = "권한을 허용하면 휴대폰의 걸음 센서를 이용해 산책 활동을 확인할 수 있어요.",
                            fontSize = 12.sp,
                            lineHeight = 19.sp,
                            color = Color(0xFF987E67)
                        )

                        Spacer(Modifier.height(15.dp))

                        Button(
                            onClick = {
                                if (
                                    Build.VERSION.SDK_INT >=
                                    Build.VERSION_CODES.Q
                                ) {
                                    permissionLauncher.launch(
                                        Manifest.permission.ACTIVITY_RECOGNITION
                                    )
                                } else {
                                    permissionGranted = true
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ForestGreen,
                                contentColor = Color.White
                            )
                        ) {
                            Text(
                                text = if (permissionRequested) {
                                    "신체 활동 권한 다시 요청"
                                } else {
                                    "신체 활동 권한 허용"
                                },
                                fontWeight = FontWeight.Bold
                            )
                        }

                        // 권한을 거부한 경우 설정 이동 안내
                        if (permissionRequested) {
                            Spacer(Modifier.height(9.dp))

                            Text(
                                text = "권한 요청 창이 나타나지 않는다면 휴대폰 설정에서 직접 허용해 주세요.",
                                fontSize = 12.sp,
                                color = Color(0xFF987E67),
                                lineHeight = 18.sp
                            )

                            Spacer(Modifier.height(9.dp))

                            OutlinedButton(
                                onClick = {
                                    val intent = Intent(
                                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS
                                    ).apply {
                                        data = Uri.fromParts(
                                            "package",
                                            context.packageName,
                                            null
                                        )
                                    }

                                    settingsLauncher.launch(intent)
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(
                                    text = "휴대폰 설정에서 권한 허용",
                                    color = Brown,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    // 권한이 허용된 상태
                    else -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "✓",
                                fontSize = 23.sp,
                                color = ForestGreen,
                                fontWeight = FontWeight.Black
                            )

                            Spacer(Modifier.width(9.dp))

                            Text(
                                text = "신체 활동 권한이 허용되었어요!",
                                fontSize = 14.sp,
                                color = Brown,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Spacer(Modifier.height(10.dp))

                        Text(
                            text = if (sensorListening) {
                                "걸음 센서가 연결되었어요. 휴대폰을 들고 걸으면 수치가 갱신됩니다."
                            } else {
                                "권한은 허용되었지만 센서 연결을 확인해야 해요."
                            },
                            fontSize = 12.sp,
                            lineHeight = 19.sp,
                            color = Color(0xFF987E67)
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            // 안내 문구
            Text(
                text = "이 화면은 개발용 테스트입니다.\n앱을 다시 열면 테스트 걸음 수는 초기화될 수 있어요.\n하루 전체 걸음 수 기록은 추후 B 미션과 연동할 예정입니다.",
                fontSize = 11.sp,
                lineHeight = 17.sp,
                color = Brown,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(24.dp))
        }
    }
}
