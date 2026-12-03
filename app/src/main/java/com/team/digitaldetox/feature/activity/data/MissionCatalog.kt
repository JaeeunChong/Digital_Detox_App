package com.team.digitaldetox.feature.activity.data

import com.team.digitaldetox.feature.activity.model.ActivityCategory
import com.team.digitaldetox.feature.activity.model.ActivityCategory.ETC
import com.team.digitaldetox.feature.activity.model.ActivityCategory.EXERCISE
import com.team.digitaldetox.feature.activity.model.ActivityCategory.HOBBY
import com.team.digitaldetox.feature.activity.model.ActivityCategory.READING
import com.team.digitaldetox.feature.activity.model.ActivityCategory.REST
import com.team.digitaldetox.feature.activity.model.ActivityCategory.STUDY
import com.team.digitaldetox.feature.activity.model.ActivityCategory.WALK

/** 미션 원본(템플릿). 오늘의 미션과 랜덤 미션은 이 목록에서 뽑습니다. */
data class MissionTemplate(
    val key: String,
    val title: String,
    val category: ActivityCategory,
    val defaultMinutes: Int
)

/**
 * 미션 목록 (회의 결정: 랜덤 미션 개수 늘리기 — B 담당).
 * 스마트폰 없이 혼자 할 수 있고, 위험하지 않은 활동만 넣었습니다.
 * 미션을 추가·수정하려면 이 목록에 한 줄씩 넣으면 됩니다. key 는 서로 겹치지 않게, 한 번 정하면 바꾸지 않습니다.
 */
object MissionCatalog {
    val templates: List<MissionTemplate> = listOf(
        // 독서
        MissionTemplate("read_book", "종이책 읽기", READING, 20),
        MissionTemplate("read_poem", "시 한 편 소리 내어 읽기", READING, 10),
        MissionTemplate("read_magazine", "잡지나 신문 읽기", READING, 15),
        MissionTemplate("read_comic", "만화책 읽기", READING, 20),
        MissionTemplate("read_reread", "좋아하는 책 다시 읽기", READING, 30),
        MissionTemplate("read_essay", "에세이 한 꼭지 읽기", READING, 15),
        MissionTemplate("read_note", "읽은 책 구절 옮겨 적기", READING, 10),
        MissionTemplate("read_library", "도서관에서 책 고르기", READING, 30),

        // 산책
        MissionTemplate("walk_outside", "동네 산책하기", WALK, 20),
        MissionTemplate("walk_park", "공원 한 바퀴 걷기", WALK, 30),
        MissionTemplate("walk_stairs", "계단으로 오르내리기", WALK, 10),
        MissionTemplate("walk_sky", "하늘 보며 천천히 걷기", WALK, 15),
        MissionTemplate("walk_newroad", "안 가 본 길로 걸어 보기", WALK, 20),
        MissionTemplate("walk_errand", "걸어서 장보기", WALK, 30),
        MissionTemplate("walk_sunset", "노을 보러 나가기", WALK, 20),
        MissionTemplate("walk_plants", "길가 꽃과 나무 살펴보기", WALK, 15),

        // 운동
        MissionTemplate("stretching", "스트레칭하기", EXERCISE, 10),
        MissionTemplate("home_workout", "맨몸 운동하기", EXERCISE, 15),
        MissionTemplate("ex_squat", "스쿼트 하기", EXERCISE, 10),
        MissionTemplate("ex_plank", "플랭크 도전하기", EXERCISE, 10),
        MissionTemplate("ex_jumprope", "줄넘기 하기", EXERCISE, 15),
        MissionTemplate("ex_yoga", "요가 동작 따라 하기", EXERCISE, 20),
        MissionTemplate("ex_dance", "음악 없이 몸 풀기 체조", EXERCISE, 10),
        MissionTemplate("ex_neck", "목·어깨 풀어 주기", EXERCISE, 10),
        MissionTemplate("ex_bike", "자전거 타기", EXERCISE, 30),
        MissionTemplate("ex_ball", "공 던지고 받기 놀이", EXERCISE, 15),

        // 공부
        MissionTemplate("study_focus", "공부에 집중하기", STUDY, 30),
        MissionTemplate("study_words", "영어 단어 외우기", STUDY, 15),
        MissionTemplate("study_review", "오늘 배운 내용 복습하기", STUDY, 20),
        MissionTemplate("study_math", "수학 문제 풀기", STUDY, 30),
        MissionTemplate("study_handwrite", "손으로 노트 정리하기", STUDY, 20),
        MissionTemplate("study_plan", "내일 공부 계획 세우기", STUDY, 10),
        MissionTemplate("study_hanja", "한자 따라 쓰기", STUDY, 15),
        MissionTemplate("study_paper", "종이 사전으로 단어 찾기", STUDY, 15),

        // 취미
        MissionTemplate("journal", "일기 쓰기", HOBBY, 10),
        MissionTemplate("drawing", "그림 그리기", HOBBY, 20),
        MissionTemplate("cook", "요리하기", HOBBY, 30),
        MissionTemplate("hobby_letter", "손편지 쓰기", HOBBY, 20),
        MissionTemplate("hobby_origami", "종이접기 하기", HOBBY, 15),
        MissionTemplate("hobby_puzzle", "퍼즐 맞추기", HOBBY, 30),
        MissionTemplate("hobby_instrument", "악기 연습하기", HOBBY, 20),
        MissionTemplate("hobby_plant", "화분에 물 주고 돌보기", HOBBY, 10),
        MissionTemplate("hobby_calligraphy", "손글씨 연습하기", HOBBY, 15),
        MissionTemplate("hobby_knit", "뜨개질 하기", HOBBY, 30),
        MissionTemplate("hobby_bake", "간단한 간식 만들기", HOBBY, 30),
        MissionTemplate("hobby_boardgame", "가족과 보드게임 하기", HOBBY, 30),

        // 휴식
        MissionTemplate("meditation", "명상하기", REST, 10),
        MissionTemplate("rest_breath", "천천히 숨쉬기", REST, 5),
        MissionTemplate("rest_tea", "차 한 잔 천천히 마시기", REST, 10),
        MissionTemplate("rest_window", "창밖 바라보며 쉬기", REST, 10),
        MissionTemplate("rest_eyes", "눈 감고 쉬기", REST, 10),
        MissionTemplate("rest_music", "음악 들으며 쉬기", REST, 15),
        MissionTemplate("rest_bath", "따뜻한 물로 씻고 쉬기", REST, 20),
        MissionTemplate("rest_sun", "햇볕 쬐기", REST, 10),

        // 기타
        MissionTemplate("tidy_room", "방 정리하기", ETC, 15),
        MissionTemplate("etc_desk", "책상 정리하기", ETC, 10),
        MissionTemplate("etc_laundry", "빨래 개기", ETC, 15),
        MissionTemplate("etc_dishes", "설거지 하기", ETC, 15),
        MissionTemplate("etc_talk", "가족과 대화하기", ETC, 20),
        MissionTemplate("etc_closet", "옷장 정리하기", ETC, 30),
        MissionTemplate("etc_pet", "반려동물과 놀아 주기", ETC, 15),
        MissionTemplate("etc_recycle", "분리수거 하기", ETC, 10)
    )
}