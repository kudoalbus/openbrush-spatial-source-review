package com.openbrush.picoviewer.ui.nook

import com.openbrush.picoviewer.domain.drawing.V3
import com.openbrush.picoviewer.domain.nook.NookDrawingMiniature.Segment
import com.pico.spatial.core.ecs.resource.MeshModel
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.Vector3
import kotlin.math.abs
import kotlin.math.pow

internal fun miniatureMesh(segments: List<Segment>): MeshModel {
    val positions = ArrayList<Vector3>(segments.size*6)
    val colors = ArrayList<Color4>(segments.size*6)
    val triangles = ArrayList<Int>(segments.size*18)
    fun linear(value: Float) = if (value <= .04045f) value/12.92f else ((value+.055f)/1.055f).pow(2.4f)
    for ((a,b,radius,ink) in segments) {
        val start = positions.size
        val direction = (b-a).unit()
        val up = if (abs(direction.y) < .9f) V3(0f,1f,0f) else V3(1f,0f,0f)
        val u = direction.cross(up).unit()*radius
        val v = direction.cross(u)*.8660254f
        val color = Color4(linear(ink.r),linear(ink.g),linear(ink.b),ink.a)
        for (end in listOf(a,b)) for (offset in listOf(u, u*-.5f+v, u*-.5f-v)) {
            val p = end+offset
            positions.add(Vector3(p.x,p.y,p.z))
            colors.add(color)
        }
        for (i in 0..2) {
            val j = (i+1)%3
            triangles.addAll(listOf(start+i,start+j,start+i+3,start+j,start+j+3,start+i+3))
        }
    }
    return MeshModel(positions,triangles,colors=colors)
}
