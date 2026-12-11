package com.openbrush.picoviewer.domain.nook

import com.openbrush.picoviewer.domain.drawing.V3
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** Stage-space triangles from one upward-facing plane. All distances are metres. */
internal class NookSupportSurface(private val vertices: List<V3>, private val indices: List<Int>) {
    fun supportHeight(center: V3, yaw: Float): Float? {
        if (!center.finite() || !yaw.isFinite()) return null
        val c = cos(yaw)
        val s = sin(yaw)
        // Include the spine overhang and outer frame at all four corners of the closed book.
        val heights = mutableListOf<Float>()
        for ((x,z) in listOf(0f to 0f, -.123f to -.058f, -.123f to .058f, .110f to -.058f, .110f to .058f)) {
            heights += heightAt(center.x + c*x + s*z, center.z - s*x + c*z) ?: return null
        }
        val upper = heights.max()
        if (upper - heights.min() > .012f || abs(upper + HALF_HEIGHT - center.y) > .15f) return null
        return upper
    }

    private fun heightAt(x: Float, z: Float): Float? {
        var i = 0
        while (i + 2 < indices.size) {
            val a = vertices.getOrNull(indices[i++])
            val b = vertices.getOrNull(indices[i++])
            val c = vertices.getOrNull(indices[i++])
            if (a == null || b == null || c == null) continue
            val bx = b.x-a.x; val bz = b.z-a.z
            val cx = c.x-a.x; val cz = c.z-a.z
            val det = bx*cz-bz*cx
            if (abs(det) <= 1e-9f) continue
            val u = ((x-a.x)*cz-(z-a.z)*cx)/det
            val v = (bx*(z-a.z)-bz*(x-a.x))/det
            if (u >= -1e-5f && v >= -1e-5f && u+v <= 1.00001f) {
                return (a.y + u*(b.y-a.y) + v*(c.y-a.y)).takeIf { it.isFinite() }
            }
        }
        return null
    }

    companion object { const val HALF_HEIGHT = .139f }
}
