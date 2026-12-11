package com.openbrush.picoviewer.domain.nook

enum class NookState { CLOSED, OPENING, OPEN, CLOSING }

data class NookPose(val hingeDegrees: Float, val forwardMeters: Float, val scale: Float, val yawDegrees: Float)

/** One display instance. All coordinates are book-local meters, front is +Z. */
class BookNookMotion {
    var state = NookState.CLOSED
        private set
    var progress = 0f
        private set
    private var yaw = 0f
    private var magnification = 1f
    val isMoving get() = state == NookState.OPENING || state == NookState.CLOSING

    fun toggle(): Boolean {
        state = when (state) {
            NookState.CLOSED -> NookState.OPENING
            NookState.OPEN -> NookState.CLOSING
            else -> return false
        }
        return true
    }

    fun advance(elapsedNanos: Long) {
        if (!isMoving) return
        val t = (elapsedNanos.coerceIn(0L, DURATION_NS).toDouble() / DURATION_NS).toFloat()
        val opening = state == NookState.OPENING
        progress = if (opening) t else 1f - t
        if (elapsedNanos >= DURATION_NS) {
            state = if (opening) NookState.OPEN else NookState.CLOSED
            if (!opening) resetView()
        }
    }

    fun turn() { if (state == NookState.OPEN) yaw = (yaw + 45f) % 360f }
    fun resize(delta: Float) {
        if (state == NookState.OPEN && delta.isFinite()) magnification = (magnification + delta).coerceIn(.65f, 1.25f)
    }
    fun resetView() { yaw = 0f; magnification = 1f }

    fun pose(): NookPose {
        fun smooth(value: Float): Float {
            val t = value.coerceIn(0f, 1f)
            return t * t * (3f - 2f * t)
        }
        // Clear the hinged leaves before the artwork grows past the window.
        val hinge = smooth(progress / .66f)
        val travel = smooth((progress - .18f) / .72f)
        val growth = smooth((progress - .36f) / .64f)
        return NookPose(108f * hinge, .20f * travel, .40f + (magnification - .40f) * growth, yaw * growth)
    }

    companion object { const val DURATION_NS = 1_200_000_000L }
}
