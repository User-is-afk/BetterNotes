package me.myraclez.betternotes

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import me.myraclez.betternotes.design.BnType

/**
 * The start animation (design: Splash): BETTERNOTES and "Better than good" with a light glint passing over,
 * and a loading bar only if the library is still loading after the glint. Never blocks input for longer
 * than the library takes to load.
 */
@Composable
fun StartAnimation(loading: Boolean) {
    val transition = rememberInfiniteTransition(label = "start")
    val glint by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(GLINT_MILLIS, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "glint",
    )
    val bar by transition.animateFloat(
        initialValue = -1f,
        targetValue = 2.6f,
        animationSpec = infiniteRepeatable(tween(1400, easing = LinearEasing)),
        label = "bar",
    )
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .semantics { contentDescription = "BetterNotes is starting" },
        contentAlignment = Alignment.Center,
    ) {
        // 104 sp on the tablet design; narrower screens scale the wordmark so it always fits on one line.
        val titleSize = (maxWidth.value / TITLE_WIDTH_RATIO).coerceAtMost(TITLE_MAX_SP)
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(22.dp)) {
            Text(
                "BETTERNOTES",
                style = TextStyle(
                    fontFamily = BnType.family,
                    fontSize = titleSize.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.sp,
                    brush = glintBrush(glint, Color(0xFFB8B8B8)),
                ),
                modifier = Modifier.padding(vertical = 10.dp).graphicsLayer { scaleY = 1.18f },
            )
            Text(
                "Better than good",
                style = TextStyle(
                    fontFamily = BnType.family,
                    fontSize = (titleSize * TAGLINE_RATIO).sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp,
                    brush = glintBrush(glint, Color(0xFF8A8A8A)),
                ),
            )
        }
        if (loading) {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 140.dp)
                    .size(180.dp, 3.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color(0xFF1E1E1E))
                    .semantics { contentDescription = "Loading your library" },
            ) {
                Box(
                    Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(0.4f)
                        .offset(x = 72.dp * bar)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color(0xFFD0D0D0)),
                )
            }
        }
    }
}

/** A diagonal white band that sweeps from right to left as `progress` goes from 1 to 0. */
private fun glintBrush(progress: Float, base: Color): Brush {
    val width = 2000f
    val center = width * (progress * 1.5f - 0.25f)
    return Brush.linearGradient(
        0f to base,
        0.42f to base,
        0.5f to Color.White,
        0.58f to base,
        1f to base,
        start = Offset(center - 600f, 0f),
        end = Offset(center + 600f, 260f),
    )
}

private const val GLINT_MILLIS = 800
private const val TITLE_MAX_SP = 104f
private const val TITLE_WIDTH_RATIO = 8.6f
private const val TAGLINE_RATIO = 30f / 104f
