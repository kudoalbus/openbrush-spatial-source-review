package com.openbrush.picoviewer.domain.drawing

/** The release grace applies only to hand pinches. Other input owns its own commit policy. */
internal class HandStrokeCapture(private val session: DrawingSession) {
    private var filtered: V3? = null
    private var releaseAt: Long? = null

    fun sample(tool: PaintTool, point: V3, now: Long, normal: V3) {
        if (tool == PaintTool.NONE) {
            filtered = null
            if (session.tool == PaintTool.NONE) return
            val released = releaseAt ?: now
            releaseAt = released
            if (now-released >= 140L) finish()
            return
        }
        if (releaseAt != null) finish()
        val previous = filtered.takeIf { session.tool == tool }
        val next = if (previous == null) point else
            previous+(point-previous)*minOf(.88f,.37f+(point-previous).length()*18f)
        filtered = next
        session.update(tool,next,now,1f,normal,minimumSpacing=.0015f)
    }

    fun menu(now: Long) {
        if (releaseAt?.let { now-it < 140L } == true) session.discardPreview()
        finish()
    }

    fun finish() {
        session.finish()
        filtered = null
        releaseAt = null
    }
}

internal class MenuTouchLatch {
    private var held = false

    fun blockUntilExit() { held = true }

    fun update(inside: Boolean, canTouch: Boolean, command: Int?): Int? {
        if (!inside) {
            held = false
            return null
        }
        if (held) return null
        if (!canTouch || command != null) held = true
        return command.takeIf { canTouch }
    }
}
