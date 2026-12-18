package com.moon.moonstream.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.OverscrollEffect
import androidx.compose.foundation.overscroll
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.Velocity
import kotlinx.coroutines.launch

/**
 * Elastic overscroll / rubber band (moon 2026-12-18): dragging a
 * row past its end moves the cards a little with resistance and
 * springs back on release — no stretch.
 */
@OptIn(ExperimentalFoundationApi::class)
private class ElasticOverscrollEffect(
    private val scope: kotlinx.coroutines.CoroutineScope,
) : OverscrollEffect {
    val offsetX = Animatable(0f)
    override val isInProgress: Boolean get() = offsetX.value != 0f
    override val effectModifier: Modifier = Modifier

    override fun applyToScroll(
        delta: Offset,
        source: NestedScrollSource,
        performScroll: (Offset) -> Offset,
    ): Offset {
        val consumed = performScroll(delta)
        val leftover = delta.x - consumed.x
        if (leftover != 0f && source == NestedScrollSource.UserInput) {
            val target = (offsetX.value + leftover * 0.35f).coerceIn(-90f, 90f)
            if (kotlin.math.abs(target - offsetX.value) > 2f) {
                scope.launch { offsetX.snapTo(target) }
            }
            return Offset(delta.x, consumed.y)
        }
        if (offsetX.value != 0f && source == NestedScrollSource.UserInput) {
            scope.launch { offsetX.animateTo(0f, spring(dampingRatio = 0.55f, stiffness = 500f)) }
        }
        return consumed
    }

    override suspend fun applyToFling(velocity: Velocity, performFling: suspend (Velocity) -> Velocity) {
        performFling(velocity)
        offsetX.animateTo(0f, spring(dampingRatio = 0.55f, stiffness = 500f))
    }
}

@OptIn(ExperimentalFoundationApi::class)
fun Modifier.elasticRow(): Modifier = composed {
    val scope = rememberCoroutineScope()
    val effect = remember { ElasticOverscrollEffect(scope) }
    this
        .graphicsLayer { translationX = effect.offsetX.value }
        .overscroll(effect)
}
