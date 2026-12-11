package com.openbrush.picoviewer.ui.nook

import android.util.Log
import com.pico.spatial.core.ecs.resource.*
import com.pico.spatial.core.math.*

/** Immutable shell materials and meshes, owned on the scene thread. */
internal class NookShellResources private constructor() {
    private val meshes = mutableListOf<MeshResource>()
    private val materials = mutableListOf<Material>()
    private var users = 0
    val meshCount get() = meshes.size
    val materialCount get() = materials.size

    private fun mesh(resource: MeshResource) = resource.also { meshes.add(it); it.toGlobal() }
    private fun finish(color: Color4, roughness: Float, metallic: Float = 0f, glow: Boolean = false): Material =
        PhysicallyBasedMaterial.create().also {
            materials.add(it)
            it.toGlobal()
            it.setBaseColor(color)
            it.setRoughness(roughness)
            it.setMetallic(metallic)
            if (glow) it.setEmissiveColor(color)
        }

    val previewInk by lazy(LazyThreadSafetyMode.NONE) {
        UnlitMaterial.create(BlendingMode.TRANSPARENT).also {
            materials.add(it)
            it.toGlobal()
            it.setBaseColor(Color4(1f,1f,1f,1f))
            it.setCullingMode(MaterialCullingMode.NONE)
            it.setApplyToneMapping(false)
        }
    }
    val block by lazy(LazyThreadSafetyMode.NONE) { mesh(MeshResource.createBox(Vector3(1f,1f,1f))) }
    val sphere by lazy(LazyThreadSafetyMode.NONE) { mesh(MeshResource.createSphere(.5f)) }
    val cylinder by lazy(LazyThreadSafetyMode.NONE) { mesh(MeshResource.createCylinder(1f,.5f)) }
    val walnut by lazy(LazyThreadSafetyMode.NONE) { finish(Color4(.27f,.104f,.045f,1f),.64f) }
    val leather by lazy(LazyThreadSafetyMode.NONE) { finish(Color4(.32f,.045f,.032f,1f),.52f) }
    val brass by lazy(LazyThreadSafetyMode.NONE) { finish(Color4(.85f,.52f,.16f,1f),.32f,.46f) }
    val lining by lazy(LazyThreadSafetyMode.NONE) { finish(Color4(.022f,.074f,.086f,1f),.84f) }
    val ivory by lazy(LazyThreadSafetyMode.NONE) { finish(Color4(.96f,.74f,.36f,1f),.43f,glow=true) }
    val paper by lazy(LazyThreadSafetyMode.NONE) { finish(Color4(.84f,.66f,.40f,1f),.86f) }
    val orbit by lazy(LazyThreadSafetyMode.NONE) { mesh(MeshResource.createTorus(.077f,.072f)) }
    val enamel by lazy(LazyThreadSafetyMode.NONE) { finish(Color4(.055f,.47f,.51f,1f),.32f,.12f) }

    fun release() {
        check(users > 0)
        users--
        Log.i("OpenBrushNook", "Shell resources users=$users meshes=$meshCount materials=$materialCount")
        if (users == 0) {
            current = null
            materials.forEach { it.close() }
            meshes.forEach { it.close() }
        }
    }

    companion object {
        private var current: NookShellResources? = null
        fun acquire(): NookShellResources {
            val resources = current ?: NookShellResources().also { current = it }
            resources.users++
            Log.i("OpenBrushNook","Shell resources users=${resources.users}")
            return resources
        }
    }
}
