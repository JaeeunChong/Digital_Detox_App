
package com.team.digitaldetox.feature.start

import android.view.SoundEffectConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.team.digitaldetox.R

@Composable
fun StartScreen(onStart: () -> Unit) {
    var isStarting by remember { mutableStateOf(false) }
    val screenScale = remember { Animatable(1f) }
    val screenAlpha = remember { Animatable(1f) }
    val view = LocalView.current
    val latestStart by rememberUpdatedState(onStart)

    // 기존 전환 효과가 끝난 뒤 한 번만 이동합니다.
    LaunchedEffect(isStarting) {
        if (!isStarting) return@LaunchedEffect
        screenScale.animateTo(0.98f, tween(80))
        screenScale.animateTo(1f, tween(90))
        coroutineScope {
            launch {
                screenScale.animateTo(1.16f, tween(480, easing = FastOutSlowInEasing))
            }
            launch {
                delay(200)
                screenAlpha.animateTo(0f, tween(280))
            }
        }
        latestStart()
    }

    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val scale = animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = tween(100),
        label = "startPress"
    )
    val motion = rememberInfiniteTransition(label = "meadow")
    val bob = motion.animateFloat(
        initialValue = -2f,
        targetValue = 2f,
        animationSpec = infiniteRepeatable(
            animation = tween(1450, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "startFloat"
    )

    Box(Modifier.fillMaxSize().background(Color(0xFFFFF5E7))) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize().graphicsLayer {
                scaleX = screenScale.value
                scaleY = screenScale.value
                alpha = screenAlpha.value
            },
            contentAlignment = Alignment.Center
        ) {
            val logoWidth = minOf(maxWidth * 0.83f, maxHeight * 0.45f, 440.dp)
            val buttonWidth = minOf(maxWidth * 0.68f, maxHeight * 0.36f, 340.dp)
            val spacing = maxHeight * 0.32f

            Image(
                painter = painterResource(R.drawable.offon_meadow_bg),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Image(
                painter = painterResource(R.drawable.offon_meadow_logo),
                contentDescription = "OFF:ON",
                modifier = Modifier.offset(y = -spacing)
                    .width(logoWidth).aspectRatio(1047f / 279f)
            )
            Image(
                painter = painterResource(R.drawable.offon_meadow_start),
                contentDescription = "시작하기",
                modifier = Modifier.offset(y = spacing)
                    .width(buttonWidth).aspectRatio(979f / 326f)
                    .clickable(
                        interactionSource = interactions,
                        indication = null,
                        role = Role.Button,
                        enabled = !isStarting,
                        onClick = {
                            if (!isStarting) {
                                isStarting = true
                                view.playSoundEffect(SoundEffectConstants.CLICK)
                            }
                        }
                    )
                    .graphicsLayer {
                        translationY = bob.value.dp.toPx()
                        scaleX = scale.value
                        scaleY = scale.value
                    }
            )
        }
    }
}
