package dev.ujhhgtg.via.ui.behavior

import android.animation.ValueAnimator
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs
import kotlin.math.max

/**
 * Pure callback-driven port of `mark.via.common.widget.v0` edge gesture tracker.
 * Emits preview arrow state to Compose instead of mutating a legacy ImageView.
 */
class PageGestureController(
    private val density: Float,
    private val canStart: () -> Boolean,
    private val signal: () -> Int,
    private val onGesture: (Int) -> Unit,
    private val onPreviewState: (direction: Int, translationX: Float, alpha: Float) -> Unit,
) {
    private var tracking = false
    private var previousX = 0
    private var previousY = 0
    private var downY = 0
    private var movedX = 0
    private var movedY = 0
    private var axis = -1
    private var viewportWidth = 0
    private var viewportHeight = 0
    private var previewPosition = 0
    private var previewStart = 0
    private var activeDirection = 0
    private var signals = 0
    private var lastTime = 0L
    private var animator: ValueAnimator? = null

    private val verticalUnit = (12 * density + .5f).toInt()
    private val directionGuard = (4 * density + .5f).toInt()
    private val previewWidth = (72 * density + .5f).toInt()
    private val threshold = previewWidth * 4 / 5

    fun reset() {
        animator?.cancel()
        animator = null
        viewportWidth = 0
        viewportHeight = 0
        activeDirection = 0
        onPreviewState(0, 0f, 0f)
    }

    /** Signal bits: 1 back, 2 forward, 4 hide toolbars, 8 show toolbars. Always returns false. */
    fun onTouch(view: View, event: MotionEvent): Boolean {
        if (viewportWidth == 0 && viewportHeight == 0) {
            viewportWidth = view.width
            viewportHeight = view.height
        }
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                animator?.cancel()
                animator = null
                signals = signal()
                tracking = false
                previousX = event.rawX.toInt()
                previousY = event.rawY.toInt()
                downY = previousY
                movedX = 0
                movedY = 0
                axis = -1
                activeDirection = 0
                onPreviewState(0, 0f, 0f)
                lastTime = SystemClock.elapsedRealtime()
            }
            MotionEvent.ACTION_MOVE -> if (tracking) {
                var dx = (event.rawX - previousX).toInt()
                var dy = (event.rawY - previousY).toInt()
                previousX = event.rawX.toInt()
                previousY = event.rawY.toInt()
                if (axis == -1) {
                    val now = SystemClock.elapsedRealtime()
                    val elapsed = max(1L, now - lastTime).toFloat()
                    val vx = dx / elapsed
                    val vy = dy / elapsed
                    lastTime = now
                    val direction = if (dx > 0) 1 else 2
                    axis = if (abs(vx) > abs(vy) && abs(vx) > .5f && abs(dx) > abs(dy) + directionGuard && hasSignal(direction)) 1 else 0
                    if (axis == 1) {
                        activeDirection = direction
                        previewStart = if (dx > 0) -10 else viewportWidth + previewWidth + 10
                        previewPosition = previewStart
                        onPreviewState(direction, previewPosition.toFloat(), 1f)
                    }
                }
                if (axis == 1) dx = dx * 8 / 10
                if (movedX + dx > threshold && dx > 0) dx = threshold - movedX
                else if (movedX + dx < -threshold && dx < 0) dx = -threshold - movedX
                if (movedX > 0 && movedX + dx <= 0 || movedX < 0 && movedX + dx >= 0) dx = 0
                if (axis == 1) {
                    dy = 0
                    previewPosition += dx
                    onPreviewState(activeDirection, previewPosition.toFloat(), 1f)
                }
                movedX += dx
                movedY += dy
            } else {
                tracking = canStart()
                movedX = 0
                movedY = 0
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                tracking = false
                if (axis == 1) {
                    val amount = threshold
                    val dir = activeDirection
                    if (event.actionMasked == MotionEvent.ACTION_CANCEL || abs(movedX) < amount) {
                        val fraction = if (amount == 0) 0f else abs(movedX).toFloat() / amount
                        val from = previewPosition.toFloat()
                        val to = previewStart.toFloat()
                        animator = ValueAnimator.ofFloat(from, to).apply {
                            duration = (fraction * 300).toLong().coerceAtLeast(1L)
                            addUpdateListener { anim ->
                                val x = anim.animatedValue as Float
                                onPreviewState(if (anim.animatedFraction >= 1f) 0 else dir, x, 1f)
                            }
                            start()
                        }
                    } else {
                        val pos = previewPosition.toFloat()
                        animator = ValueAnimator.ofFloat(1f, 0f).apply {
                            duration = 300L
                            addUpdateListener { anim ->
                                val a = anim.animatedValue as Float
                                onPreviewState(if (a <= 0.01f) 0 else dir, pos, a)
                            }
                            start()
                        }
                        if (movedX >= amount) onGesture(1) else if (movedX <= -amount) onGesture(2)
                    }
                } else if (event.actionMasked == MotionEvent.ACTION_UP) {
                    val dy = event.rawY.toInt() - downY
                    if (abs(dy) > verticalUnit * 3) {
                        val direction = if (dy > 0) 8 else 4
                        if (hasSignal(direction)) onGesture(direction)
                    }
                }
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                if (axis == 1) onPreviewState(0, 0f, 0f)
                axis = 0
            }
        }
        return false
    }

    private fun hasSignal(mask: Int) = signals and mask == mask
}
