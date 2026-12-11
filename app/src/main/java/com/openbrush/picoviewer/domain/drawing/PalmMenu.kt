package com.openbrush.picoviewer.domain.drawing

/** Basis of the support-hand menu. The front of the palette is its local +Y. */
internal data class PalmMenuFrame(val x: V3, val y: V3, val z: V3, val origin: V3) {
    companion object {
        fun from(wrist: V3, middle: V3, index: V3, little: V3, left: Boolean): PalmMenuFrame? {
            val forward = middle - wrist
            val dorsal = (index - little).cross(forward)
            if (!forward.finite() || !dorsal.finite() || forward.length() <= .025f || dorsal.length() <= .0001f) {
                return null
            }
            val y = dorsal.unit() * (if (left) -1f else 1f)
            val z = forward.unit() * -1f
            val x = y.cross(z).unit()
            return PalmMenuFrame(x,z.cross(x),z,(wrist+middle)*.5f)
        }
    }
}

internal enum class PalmMenuFace { FALLBACK, PALM, BACK }

internal fun PalmMenuFrame.near(point: V3): Boolean {
    val delta = point-origin
    return kotlin.math.abs(delta.dot(x)) < .24f && kotlin.math.abs(delta.dot(y)) < .18f &&
        kotlin.math.abs(delta.dot(z)) < .24f
}

/** Keep the longer occlusion grace only while there has been a recent approach. */
internal class PalmMenuGate {
    var face = PalmMenuFace.FALLBACK; private set
    private var tracked: Long? = null
    private var near: Long? = null

    fun reset() {
        face = PalmMenuFace.FALLBACK
        tracked = null
        near = null
    }

    fun update(up: Float?, now: Long, interacting: Boolean, sampleAt: Long = now): PalmMenuFace {
        if (interacting) near = sampleAt
        if (up != null && up.isFinite()) {
            tracked = sampleAt
            if (up >= .32f) face = PalmMenuFace.PALM
            if (up <= -.32f) face = PalmMenuFace.BACK
        } else {
            val last = tracked ?: return face
            val nearby = near?.let { now-it < 400L } == true
            val grace = if (nearby) 1150L else 600L
            if (now-last > grace) reset()
        }
        return face
    }
}
