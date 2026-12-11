package com.openbrush.picoviewer.domain.nook

import com.openbrush.picoviewer.domain.drawing.*

/** A bounded display mesh. Each prism ends at an ink, colour or erasure boundary. */
internal object NookDrawingMiniature {
    const val MAX_SEGMENTS = 768
    data class Segment(val a: V3, val b: V3, val radius: Float, val color: InkColor)
    private data class Run(val interval: ArcSpan, val color: InkColor)

    fun isLarge(strokes: List<PaintStroke>) =
        strokes.size >= 32 || strokes.sumOf { it.points.size.toLong() } >= 2048

    fun sample(strokes: List<PaintStroke>): List<Segment> {
        val visible = strokes.filter { it.style.color.a > 0 && it.visibleSpans().isNotEmpty() }
        val count = minOf(visible.size, MAX_SEGMENTS)
        return buildList {
            for (i in 0 until count) {
                val stroke = visible[spread(i, count, visible.size)]
                val budget = (i + 1) * MAX_SEGMENTS / count - i * MAX_SEGMENTS / count
                val runs = runs(stroke)
                val n = minOf(budget, runs.size)
                for (j in 0 until n) {
                    val run = runs[spread(j, n, runs.size)]
                    val span = run.interval
                    val steps = minOf(stroke.points.lastIndex, (j+1)*budget/n - j*budget/n)
                    var a = stroke.pointAt(span.start)
                    for (k in 1..steps) {
                        val b = stroke.pointAt(if (k == steps) span.end else span.start + (span.end-span.start)*k/steps)
                        if ((b.position-a.position).length() > 1e-7f)
                            add(Segment(a.position,b.position,stroke.style.radius((a.pressure+b.pressure)*.5f),run.color))
                        a = b
                    }
                }
            }
        }
    }

    private fun spread(i: Int, count: Int, total: Int): Int =
        if (count == 1) total/2 else (i.toLong()*(total-1)/(count-1)).toInt()

    private fun runs(stroke: PaintStroke): List<Run> = buildList {
        var index = 0
        for (span in stroke.visibleSpans()) {
            var at = span.start
            while (index < stroke.recolored.size && stroke.recolored[index].span.end <= at) index++
            while (index < stroke.recolored.size && stroke.recolored[index].span.start < span.end) {
                val edit = stroke.recolored[index]
                if (at < edit.span.start) add(Run(ArcSpan(at,edit.span.start),stroke.style.color))
                val end = minOf(span.end,edit.span.end)
                val start = maxOf(at,edit.span.start)
                if (end > start) add(Run(ArcSpan(start,end),edit.color.copy(a=stroke.style.color.a)))
                at = end
                if (edit.span.end > span.end) break
                index++
            }
            if (at < span.end) add(Run(ArcSpan(at,span.end),stroke.style.color))
        }
    }
}
