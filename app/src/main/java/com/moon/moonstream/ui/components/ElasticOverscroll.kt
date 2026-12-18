package com.moon.moonstream.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Velocity
import kotlinx.coroutines.launch

/**
 * Elastic overscroll (moon 2026-12-19): dragging a row past its
 * end moves the whole row in the drag direction with resistance
 * and springs back — posters never stretch. Manual nested-scroll
 * because the platform overscroll effect stretched instead.
 */
fun Modifier.elasticRow(): Modifier = composed {
    val scope = rememberCoroutineScope()
    val offsetX = remember { Animatable(0f) }
    val connection = remember {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (source == NestedScrollSource.UserInput && available.x != 0f) {
                    val target = (offsetX.value + available.x * 0.4f).coerceIn(-110f, 110f)
                    scope.launch { offsetX.snapTo(target) }
                    return Offset(available.x, 0f)
                }
                return Offset.Zero
            }

            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (offsetX.value != 0f && source == NestedScrollSource.UserInput) {
                    scope.launch {
                        offsetX.animateTo(0f, spring(dampingRatio = 0.55f, stiffness = 500f))
                    }
                }
                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                offsetX.animateTo(0f, spring(dampingRatio = 0.55f, stiffness = 500f))
                return Velocity.Zero
            }
        }
    }
    this
        .nestedScroll(connection)
        .graphicsLayer { translationX = offsetX.value }
}
