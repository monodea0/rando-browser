package com.example.universalplayer.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt

enum class SpeedGestureState {
    IDLE,
    RAMPING,
    LOCKED
}

private val GestureChip = Color(0xFF231C11)
private val GestureBorder = Color(0xFFD9A33A)
private val GestureGold = Color(0xFFD9A33A)
private val GestureIvory = Color(0xFFF6F1E7)

/**
 * Empty-video-space hold-slide-lock speed gesture.
 * Leave seekbar, fullscreen, and control buttons outside this layer.
 */
@Composable
fun PlayerGestureOverlay(
    mediaKey: String,
    minSpeed: Float = 1.0f,
    maxSpeed: Float = 3.0f,
    stepSize: Float = 0.25f,
    holdTimeoutMs: Long = 320L,
    slideSpanPx: Float = 260f,
    onSpeedChanged: (speed: Float, state: SpeedGestureState) -> Unit,
    onDoubleTapToggleZoom: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var gestureState by remember { mutableStateOf(SpeedGestureState.IDLE) }
    var activeSpeed by remember { mutableFloatStateOf(1.0f) }
    var lastTapTimeMs by remember { mutableStateOf(0L) }

    fun quantize(raw: Float): Float {
        val clamped = raw.coerceIn(minSpeed, maxSpeed)
        val steps = (clamped / stepSize).roundToInt()
        return (steps * stepSize).coerceIn(minSpeed, maxSpeed)
    }

    fun resetToNormal() {
        gestureState = SpeedGestureState.IDLE
        activeSpeed = 1.0f
        onSpeedChanged(1.0f, SpeedGestureState.IDLE)
    }

    DisposableEffect(mediaKey) {
        resetToNormal()
        onDispose {}
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(mediaKey) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)

                    // Any subsequent touch while LOCKED immediately resets to 1.0x and hides badge,
                    // without consuming so the touched control/action still executes.
                    if (gestureState == SpeedGestureState.LOCKED) {
                        resetToNormal()
                        return@awaitEachGesture
                    }

                    val startX = down.position.x
                    val startY = down.position.y
                    val downTime = down.uptimeMillis
                    var enteredRamp = false

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            if (enteredRamp) {
                                gestureState = SpeedGestureState.LOCKED
                                onSpeedChanged(activeSpeed, SpeedGestureState.LOCKED)
                                change.consume()
                            } else {
                                val moved = hypotDist(change.position.x - startX, change.position.y - startY)
                                val duration = change.uptimeMillis - downTime
                                if (moved < 24f && duration < holdTimeoutMs) {
                                    val now = change.uptimeMillis
                                    if (now - lastTapTimeMs in 1..300) {
                                        lastTapTimeMs = 0L
                                        onDoubleTapToggleZoom()
                                    } else {
                                        lastTapTimeMs = now
                                    }
                                }
                            }
                            break
                        }

                        val elapsed = change.uptimeMillis - downTime
                        val dx = change.position.x - startX
                        if (!enteredRamp && (elapsed >= holdTimeoutMs || abs(dx) > 28f)) {
                            enteredRamp = true
                            gestureState = SpeedGestureState.RAMPING
                            activeSpeed = quantize(1.25f)
                            onSpeedChanged(activeSpeed, SpeedGestureState.RAMPING)
                        }

                        if (enteredRamp) {
                            val ratio = (dx / slideSpanPx).coerceIn(-0.5f, 1.5f)
                            val target = quantize(1.25f + ratio * (maxSpeed - 1.0f))
                            if (target != activeSpeed) {
                                activeSpeed = target
                                onSpeedChanged(activeSpeed, SpeedGestureState.RAMPING)
                            }
                            change.consume()
                        }
                    }
                }
            }
    ) {
        AnimatedVisibility(
            visible = gestureState != SpeedGestureState.IDLE,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 18.dp)
        ) {
            val suffix = if (gestureState == SpeedGestureState.LOCKED) " • LOCKED" else " • RAMP"
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = GestureChip.copy(alpha = 0.96f),
                modifier = Modifier.border(
                    1.dp,
                    GestureBorder.copy(alpha = 0.85f),
                    RoundedCornerShape(16.dp)
                )
            ) {
                Text(
                    text = "${String.format("%.2f", activeSpeed).trimEnd('0').trimEnd('.')}x$suffix",
                    color = if (gestureState == SpeedGestureState.LOCKED) GestureIvory else GestureGold,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }
        }
    }
}

private fun hypotDist(dx: Float, dy: Float): Float =
    kotlin.math.sqrt(dx * dx + dy * dy)
