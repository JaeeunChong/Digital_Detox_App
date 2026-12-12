package com.team.digitaldetox.feature.world

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.random.Random

/** What the village character says when it is tapped, one line at a time. */
internal val CharacterTalks = listOf(
    "서두르지 않아도 괜찮아요. 함께 천천히 걸어요.",
    "오늘은 어떤 즐거운 일이 있었나요?",
    "잠깐 휴대폰을 내려놓고 기지개를 켜 볼까요?",
    "작은 쉼도 멋진 시작이에요!",
    "안녕하세요! 오늘도 만나서 반가워요."
)

/** A random line from [CharacterTalks] other than [previous], so two taps never say the same thing. */
internal fun nextCharacterTalk(previous: String?, random: Random = Random): String =
    CharacterTalks.filter { it != previous }.random(random)

/** How long the character's line stays over its head. */
internal const val CharacterTalkMillis = 3_000L

/**
 * The character's [line] on the pixel panel, drawn over its head. The panel is as wide as the line,
 * so every line fits on one row on a phone; a very narrow screen wraps it at a space.
 */
@Composable
internal fun CharacterSpeech(line: String, modifier: Modifier = Modifier) {
    Text(
        text = keepWords(line),
        color = CardInk,
        fontSize = 14.sp,
        fontWeight = FontWeight.Bold,
        lineHeight = 19.sp,
        textAlign = TextAlign.Center,
        modifier = modifier
            .dotPanel(corner = 14.dp)
            .padding(horizontal = 16.dp, vertical = 10.dp)
    )
}
