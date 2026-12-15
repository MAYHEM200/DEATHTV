package com.xupertv.androidtv.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xupertv.androidtv.R
import com.xupertv.androidtv.ui.theme.LocalDeviceUiMode
import com.xupertv.androidtv.ui.theme.XuperColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun XuperSplashScreen(
    onFinished: () -> Unit
) {
    val logoScale = remember { Animatable(0.72f) }
    val logoAlpha = remember { Animatable(0f) }
    val subtitleAlpha = remember { Animatable(0f) }
    val barProgress = remember { Animatable(0f) }

    val pulseTransition = rememberInfiniteTransition(label = "deathGlow")
    val glowAlpha by pulseTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.62f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glowAlpha"
    )

    LaunchedEffect(Unit) {
        launch {
            logoAlpha.animateTo(1f, animationSpec = tween(420, easing = FastOutSlowInEasing))
        }
        launch {
            logoScale.animateTo(1f, animationSpec = tween(560, easing = FastOutSlowInEasing))
        }
        launch {
            delay(200)
            subtitleAlpha.animateTo(1f, animationSpec = tween(360))
        }
        launch {
            barProgress.animateTo(1f, animationSpec = tween(1150, easing = FastOutSlowInEasing))
        }
        delay(1300)
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(XuperColors.BgBlack),
        contentAlignment = Alignment.Center
    ) {
        // Dramatic crimson radial cinema glow
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            XuperColors.GoldPrimary.copy(alpha = glowAlpha * 0.42f),
                            Color(0xD80A080C),
                            XuperColors.BgBlack
                        )
                    )
                )
        )

        val deviceUi = LocalDeviceUiMode.current
        val logoSize = if (deviceUi.isCompactPhone) 108.dp else 128.dp
        val titleSize = if (deviceUi.isCompactPhone) 38.sp else 46.sp
        val barWidthDp = if (deviceUi.isCompactPhone) 200f else 240f

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.death_tv_logo),
                contentDescription = "DEATH TV",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(logoSize)
                    .scale(logoScale.value)
                    .alpha(logoAlpha.value)
            )

            Spacer(Modifier.height(14.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .scale(logoScale.value)
                    .alpha(logoAlpha.value)
            ) {
                Text(
                    text = "DEATH",
                    color = XuperColors.TextPrimary,
                    fontSize = titleSize,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 6.sp
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "TV",
                    color = XuperColors.GoldPrimary,
                    fontSize = titleSize,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 4.sp
                )
            }

            Spacer(Modifier.height(8.dp))

            Text(
                text = "CINEMA  •  SERIES  •  LIVE TV",
                color = XuperColors.TextSecondary,
                fontSize = if (deviceUi.isCompactPhone) 11.sp else 13.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = if (deviceUi.isCompactPhone) 3.sp else 4.sp,
                modifier = Modifier.alpha(subtitleAlpha.value)
            )

            Spacer(Modifier.height(28.dp))

            Box(
                modifier = Modifier
                    .width(barWidthDp.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0x28FFFFFF))
                    .alpha(subtitleAlpha.value)
            ) {
                Box(
                    modifier = Modifier
                        .width((barWidthDp * barProgress.value).dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(XuperColors.GoldDeep, XuperColors.GoldPrimary, XuperColors.GoldHighlight)
                            )
                        )
                )
            }
        }
    }
}
