package com.openbrush.picoviewer.domain.nook

import com.openbrush.picoviewer.domain.drawing.V3
import kotlin.math.min

/** Fits the source under a presentation-only pivot, leaving its authored transform intact. */
internal data class NookArtworkFit(val scale: Float, val offset: V3) {
    companion object {
        fun from(center: V3, halfExtent: V3): NookArtworkFit? {
            if (!center.finite() || !halfExtent.finite()) return null
            val (x, y, z) = halfExtent
            if (minOf(x, y, z) < 0f) return null
            // In miniature these limits become at most 9.6 x 13.6 x 7.2 cm inside the case.
            // The open volume also needs clearance in front when the artwork is rotated.
            val radius = Math.hypot(Math.hypot(x.toDouble(), y.toDouble()), z.toDouble())
            if (radius <= 0.0) return null
            val horizontalRadius = Math.hypot(x.toDouble(), z.toDouble())
            val scale = min(.12 / horizontalRadius, min(.17 / y, .09 / z)).toFloat()
            val offset = center * -scale
            if (!scale.isFinite() || scale <= 0f || !offset.finite()) return null
            return NookArtworkFit(scale, offset)
        }
    }
}
