package com.moon.moonstream.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moon.moonstream.ui.theme.MsColors
import kotlinx.coroutines.delay

/**
 * In-app toast replacing android.widget.Toast. Show via [MsToastHostState].
 */
class MsToastHostState {
    var message by mutableStateOf<String?>(null)
        private set
    private var generation = 0

    fun show(msg: String) {
        generation++
        message = msg
    }

    internal fun dismissIf(gen: Int) {
        if (gen == generation) message = null
    }

    internal fun currentGen(): Int = generation
}

@Composable
fun MsToastHost(
    state: MsToastHostState,
    modifier: Modifier = Modifier,
    durationMs: Long = 2200,
) {
    val msg = state.message
    val gen = state.currentGen()
    LaunchedEffect(msg, gen) {
        if (msg != null) {
            delay(durationMs)
            state.dismissIf(gen)
        }
    }
    var dragX by remember(gen) { mutableFloatStateOf(0f) }
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.BottomCenter,
    ) {
        AnimatedVisibility(
            visible = msg != null,
            enter = slideInVertically { it / 2 } + fadeIn(),
            exit = slideOutVertically { it / 2 } + fadeOut(),
        ) {
            // Telegram-style box (moon's 2026-12-16): not full width,
            // edges free, just above the bottom pill with a small gap,
            // swipe sideways to dismiss, auto-dismiss after its time.
            Text(
                text = msg.orEmpty(),
                style = MaterialTheme.typography.bodyMedium,
                fontSize = 14.sp,
                color = Color.White,
                textAlign = TextAlign.Start,
                modifier = Modifier
                    .padding(start = 16.dp, end = 16.dp, bottom = 88.dp)
                    .fillMaxWidth()
                    .graphicsLayer {
                        translationX = dragX
                        alpha = 1f - (kotlin.math.abs(dragX) / 600f).coerceIn(0f, 0.7f)
                    }
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF2B2B2E).copy(alpha = 0.96f))
                    .pointerInput(gen) {
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                if (kotlin.math.abs(dragX) > 120f) {
                                    state.dismissIf(gen)
                                } else {
                                    dragX = 0f
                                }
                            },
                            onDragCancel = { dragX = 0f },
                        ) { change, dragAmount ->
                            change.consume()
                            dragX += dragAmount
                        }
                    }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            )
        }
    }
}

/** App-wide toast state. Screens call MsToast.show("...") instead of Toast.makeText. */
object MsToast {
    val host = MsToastHostState()
    fun show(msg: String) = host.show(msg)
}
