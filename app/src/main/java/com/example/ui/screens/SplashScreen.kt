package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.*
import kotlinx.coroutines.delay

/**
 * Exact BGS Opening Sequence:
 * 1. Black screen
 * 2. Animated BGS logo
 * 3. BLIZZARD GAME STUDIO
 * 4. BGS COMMAND CORE
 * 5. Slogan: LESS TALK, MORE PLAY. -> Dashboard
 */
@Composable
fun SplashScreen(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    var stage by remember { mutableIntStateOf(0) }
    val logoScale = remember { Animatable(0.68f) }
    val logoAlpha = remember { Animatable(0f) }
    val progress = remember { Animatable(0f) }

    val pulseTransition = rememberInfiniteTransition(label = "halo_pulse")
    val haloScale by pulseTransition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "halo_scale"
    )

    LaunchedEffect(Unit) {
        // Stage 0: pure black screen beat
        delay(320)
        // Stage 1: animated BGS logo
        stage = 1
        logoAlpha.animateTo(1f, tween(520))
        logoScale.animateTo(1f, tween(580, easing = FastOutSlowInEasing))
        delay(220)
        // Stage 2: BLIZZARD GAME STUDIO
        stage = 2
        delay(500)
        // Stage 3: BGS COMMAND CORE
        stage = 3
        delay(480)
        // Stage 4: Slogan LESS TALK, MORE PLAY.
        stage = 4
        progress.animateTo(1f, tween(780, easing = FastOutSlowInEasing))
        delay(260)
        onFinished()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(BgsBlack)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onFinished
            )
            .testTag("splash_screen")
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center
    ) {
        // Ambient radial ice-blue + gold aura behind emblem
        if (stage >= 1) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height * 0.42f)
                val radius = size.minDimension * 0.42f * haloScale
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            BgsIceBlue.copy(alpha = 0.14f),
                            BgsGold.copy(alpha = 0.06f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = radius
                    ),
                    radius = radius,
                    center = center
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Animated BGS Logo
            Box(
                modifier = Modifier
                    .size(132.dp)
                    .scale(logoScale.value)
                    .alpha(logoAlpha.value)
                    .clip(RoundedCornerShape(30.dp))
                    .border(
                        width = 1.5.dp,
                        brush = Brush.linearGradient(
                            listOf(BgsGold, BgsIceBlue)
                        ),
                        shape = RoundedCornerShape(30.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.bgs_emblem_fg),
                    contentDescription = stringResource(R.string.cd_bgs_logo),
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            }

            Spacer(Modifier.height(30.dp))

            // 3. BLIZZARD GAME STUDIO
            AnimatedVisibility(
                visible = stage >= 2,
                enter = fadeIn(tween(420)) + slideInVertically(tween(420)) { 18 }
            ) {
                Text(
                    text = stringResource(R.string.studio_name),
                    style = MaterialTheme.typography.labelLarge.copy(
                        letterSpacing = 3.2.sp,
                        fontSize = 13.sp
                    ),
                    color = BgsGold,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(Modifier.height(10.dp))

            // 4. BGS COMMAND CORE
            AnimatedVisibility(
                visible = stage >= 3,
                enter = fadeIn(tween(450)) + slideInVertically(tween(450)) { 20 }
            ) {
                Text(
                    text = "BGS COMMAND CORE",
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontSize = 27.sp,
                        letterSpacing = 1.5.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = BgsTextPrimary,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(Modifier.height(14.dp))

            // 5. Slogan + progress rail
            AnimatedVisibility(
                visible = stage >= 4,
                enter = fadeIn(tween(380)) + slideInVertically(tween(380)) { 14 }
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .width(64.dp)
                            .height(2.dp)
                            .background(
                                Brush.horizontalGradient(listOf(BgsIceBlue, BgsGold))
                            )
                    )
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = stringResource(R.string.slogan),
                        style = MaterialTheme.typography.labelMedium.copy(
                            letterSpacing = 2.6.sp,
                            fontSize = 12.sp
                        ),
                        color = BgsIceBlue,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(28.dp))
                    LinearProgressIndicator(
                        progress = { progress.value },
                        modifier = Modifier
                            .width(180.dp)
                            .height(3.dp)
                            .clip(RoundedCornerShape(2.dp)),
                        color = BgsGold,
                        trackColor = BgsSurfaceHigh
                    )
                }
            }
        }

        // Subtle skip hint
        Text(
            text = "TAP TO ENTER",
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.8.sp),
            color = BgsTextMuted.copy(alpha = if (stage >= 1) 0.7f else 0f),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 28.dp)
        )
    }
}
