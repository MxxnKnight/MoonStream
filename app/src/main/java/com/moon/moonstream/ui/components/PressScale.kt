package com.moon.moonstream.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput

/**
 * Card press scale (moon 2026-12-18): whole card — poster plus
 * name/year/type — shrinks a touch while pressed and springs
 * back on release. Observes touches without consuming them, so
 * click/long-press handlers underneath keep working.
 */
fun Modifier.pressScale(pressedScale: Float = 0.93f): Modifier = composed {
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 600f),
        label = "pressScale",
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .pointerInput(Unit) {
            awaitPointerEventScope {
                var downPos: androidx.compose.ui.geometry.Offset? = null
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull()
                    if (change == null || !change.pressed) {
                        pressed = false
                        downPos = null
                    } else {
                        if (downPos == null) downPos = change.position
                        // Dragging a row must not stretch the card
                        // (moon 2026-12-18): cancel scale on move.
                        val moved = (change.position - downPos!!).getDistance()
                        pressed = moved < 24f
                    }
                }
            }
        }
}
