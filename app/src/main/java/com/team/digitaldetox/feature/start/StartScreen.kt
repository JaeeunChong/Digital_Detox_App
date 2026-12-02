package com.team.digitaldetox.feature.start

import android.view.SoundEffectConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.team.digitaldetox.R
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun StartScreen(
    onStart: () -> Unit
) {
    // 중복 터치 방지
    var isStarting by remember {
        mutableStateOf(false)
    }

    // 화면 확대 및 투명도
    val screenScale = remember {
        Animatable(1f)
    }

    val screenAlpha = remember {
        Animatable(1f)
    }

    val view = LocalView.current

    // START 버튼을 누르면 실행되는 애니메이션
    LaunchedEffect(isStarting) {
        if (isStarting) {

            // 1. 버튼을 누른 듯한 짧은 반응
            screenScale.animateTo(
                targetValue = 0.98f,
                animationSpec = tween(
                    durationMillis = 80
                )
            )

            screenScale.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = 90
                )
            )

            // 2. 숲 화면이 확대되면서 사라짐
            coroutineScope {
                launch {
                    screenScale.animateTo(
                        targetValue = 1.16f,
                        animationSpec = tween(
                            durationMillis = 480,
                            easing = FastOutSlowInEasing
                        )
                    )
                }

                launch {
                    delay(200)

                    screenAlpha.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(
                            durationMillis = 280
                        )
                    )
                }
            }

            // 3. 애니메이션 종료 후 다음 화면 이동
            onStart()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFFFF5E7))
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = screenScale.value
                    scaleY = screenScale.value
                    alpha = screenAlpha.value
                }
        ) {
            // 원본 이미지 크기: 921 x 2048
            // 화면 비율에 따라 클릭 영역 위치 조정
            val imageScale = maxOf(
                maxWidth.value / 921f,
                maxHeight.value / 2048f
            )

            val cropLeft =
                (maxWidth.value - 921f * imageScale) / 2f

            val cropTop =
                (maxHeight.value - 2048f * imageScale) / 2f

            // 픽셀 숲 배경
            Image(
                painter = painterResource(
                    R.drawable.start_background
                ),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )

            // 이미지 속 START 간판의 터치 영역
            Box(
                modifier = Modifier
                    .offset(
                        x = (cropLeft + 225f * imageScale).dp,
                        y = (cropTop + 945f * imageScale).dp
                    )
                    .size(
                        width = (480f * imageScale).dp,
                        height = (165f * imageScale).dp
                    )
                    .clickable(
                        interactionSource = remember {
                            MutableInteractionSource()
                        },
                        indication = null,
                        enabled = !isStarting,
                        role = Role.Button,
                        onClickLabel = "시작하기"
                    ) {
                        view.playSoundEffect(
                            SoundEffectConstants.CLICK
                        )
                        isStarting = true
                    }
            )
        }
    }
}
