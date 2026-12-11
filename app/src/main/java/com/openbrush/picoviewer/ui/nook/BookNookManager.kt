package com.openbrush.picoviewer.ui.nook

import android.content.Context
import android.util.Log
import com.openbrush.picoviewer.R
import com.openbrush.picoviewer.domain.drawing.BrushAudioFrame
import com.openbrush.picoviewer.domain.drawing.V3
import com.openbrush.picoviewer.domain.nook.NookArtworkFit
import com.openbrush.picoviewer.ui.studio.StrokeRenderer
import com.openbrush.picoviewer.ui.viewer.components.ArtworkWindowSource
import com.openbrush.picoviewer.ui.viewer.components.BrushMaterialRuntime
import com.openbrush.picoviewer.ui.viewer.components.readDrawingPreview
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import com.openbrush.picoviewer.domain.nook.NookDrawingMiniature
import com.openbrush.picoviewer.domain.drawing.PaintStroke
import com.openbrush.picoviewer.data.DrawingWorkspaceFiles
import com.pico.spatial.ui.foundation.content.Source
import com.pico.spatial.ui.foundation.content.loadFrom
import java.io.File
import com.openbrush.picoviewer.domain.nook.BookNookMotion
import com.pico.spatial.core.ecs.*
import com.pico.spatial.core.ecs.resource.*
import com.pico.spatial.core.math.*
import kotlin.math.cos
import kotlin.math.sin

/** One window owns its shell, artwork and native resource references. */
internal class BookNookManager(private val instance: String) : AutoCloseable {
    val motion = BookNookMotion()
    val root = Entity()
    private val shell = NookShellResources.acquire()
    private var hitShape: ShapeResource? = null
    private var physics: PhysicsMaterialResource? = null
    private val left = Entity().also(root::addChild)
    private val right = Entity().also(root::addChild)
    private val artwork = Entity().also(root::addChild)
    private var modelCount = 0
    private var closed = false
    private var renderer: StrokeRenderer? = null
    private var miniature: Entity? = null
    private var miniatureMesh: MeshResource? = null
    private var fullMount: Entity? = null
    private var lazyDrawing: ArtworkWindowSource.Drawing? = null
    private val detailLock = Mutex()
    private var releaseJob: Job? = null
    private val lifetime = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val importedMaterials = mutableListOf<Material>()

    private fun transform(entity: Entity) = requireNotNull(entity.components[TransformComponent::class.java])
    private fun model(parent: Entity, mesh: MeshResource, material: Material, x: Float, y: Float, z: Float,
                      sx: Float, sy: Float, sz: Float): Entity {
        val part = ModelEntity(mesh, material)
        parent.addChild(part)
        transform(part).setPosition(Vector3(x,y,z)).setScaleVector(Vector3(sx,sy,sz))
        modelCount++
        return part
    }

    private fun rotation(degrees: Float, axis: Vector3): Quat {
        val angle = Math.toRadians(degrees.toDouble()) * .5
        val s = sin(angle).toFloat()
        return Quat(axis.x*s,axis.y*s,axis.z*s,cos(angle).toFloat())
    }

    fun build(withOrrery: Boolean) {
        root.setName("BookNook_" + instance)
        val block = shell.block
        val sphere = shell.sphere
        val cylinder = shell.cylinder
        val walnut = shell.walnut
        val leather = shell.leather
        val brass = shell.brass
        val lining = shell.lining
        val ivory = shell.ivory
        fun box(parent: Entity, material: Material, x:Float,y:Float,z:Float,w:Float,h:Float,d:Float) =
            model(parent,block,material,x,y,z,w,h,d)

        // Walnut case, leather spine and gilt raised bands. The front is open to the interior.
        box(root,walnut,0f,0f,-.050f,.206f,.276f,.014f)
        box(root,lining,0f,0f,-.041f,.186f,.253f,.005f)
        for (sign in listOf(-1f,1f)) {
            box(root,walnut,0f,sign*.133f,0f,.216f,.014f,.110f)
            box(root,leather,sign*.100f,0f,0f,.013f,.271f,.104f)
            box(root,brass,0f,sign*.130f,.055f,.210f,.003f,.003f)
        }
        // Convex binding and its raised bands project past the case on the left.
        model(root,cylinder,leather,-.105f,0f,0f,.033f,.277f,.111f)
        for (y in listOf(-.104f,-.081f,.081f,.104f))
            model(root,cylinder,brass,-.105f,y,0f,.035f,.004f,.114f)
        val paper = shell.paper
        for (y in listOf(-.123f,.123f)) {
            box(root,paper,.006f,y,0f,.193f,.011f,.105f)
            box(root,walnut,.006f,y,.0526f,.193f,.0014f,.001f)
        }
        for ((x,y) in listOf(-.065f to .063f,.052f to .083f,.071f to .037f,-.048f to .090f))
            model(root,sphere,ivory,x,y,-.038f,.0035f,.0035f,.002f)


        // Each cover is a real framed window leaf, with its origin at the outer hinge.
        fun leaf(pivot: Entity, side: Float) {
            transform(pivot).setPosition(Vector3(side*.098f,0f,.055f))
            val mid = -side*.048f
            box(pivot,leather,-side*.008f,0f,0f,.016f,.252f,.010f)
            box(pivot,walnut,-side*.091f,0f,0f,.009f,.252f,.009f)
            for (sign in listOf(-1f,1f)) {
                box(pivot,leather,mid,sign*.107f,0f,.095f,.037f,.010f)
                box(pivot,brass,mid,sign*.088f,.006f,.095f,.004f,.003f)
            }
            box(pivot,brass,-side*.088f,0f,.005f,.003f,.174f,.003f)
            model(pivot,sphere,ivory,-side*.090f,0f,.010f,.009f,.009f,.009f)
        }
        leaf(left,-1f); leaf(right,1f)
        if (withOrrery) {
            val orbit = shell.orbit
            val enamel = shell.enamel
            // Synthetic orrery. Both animated states reference this exact subtree.
            box(artwork,walnut,0f,-.084f,0f,.082f,.012f,.060f)
            box(artwork,brass,0f,-.068f,0f,.012f,.026f,.012f)
            model(artwork,sphere,enamel,0f,0f,0f,.079f,.079f,.079f)
            val a = model(artwork,orbit,brass,0f,0f,0f,1f,1f,1f)
            transform(a).setQuaternion(rotation(65f,Vector3(1f,0f,0f)))
            val b = model(artwork,orbit,brass,0f,0f,0f,.82f,.82f,.82f)
            transform(b).setQuaternion(rotation(53f,Vector3(0f,0f,1f)))
            model(artwork,sphere,ivory,.067f,.028f,.020f,.017f,.017f,.017f)
        }

        val shape = ShapeResource.createBox(Vector3(.244f,.28f,.114f)).also { hitShape=it }
        val physical = PhysicsMaterialResource().also { physics=it }
        root.components.set(CollisionComponent(listOf(shape),physical))
        root.components.set(InteractableComponent())
        applyPose()
        Log.i("OpenBrushNook","created instance=$instance models=$modelCount sharedMeshes=${shell.meshCount} sharedMaterials=${shell.materialCount} artwork=${artwork.id}")
    }

    suspend fun load(context: Context, source: ArtworkWindowSource) {
        if (source !is ArtworkWindowSource.Drawing) {
            loadFull(context, source)
            return
        }
        val files = DrawingWorkspaceFiles(context)
        val strokes = withContext(Dispatchers.IO) {
            check(files.exists(source.id)) { context.getString(R.string.nook_missing) }
            files.read(source.id)
        }
        if (!NookDrawingMiniature.isLarge(strokes)) {
            loadFull(context,source,strokes)
            return
        }
        val mesh = withContext(Dispatchers.Default) {
            val segments = NookDrawingMiniature.sample(strokes)
            if (segments.isEmpty()) null else miniatureMesh(segments)
        }
        if (closed) throw CancellationException("Book closed")
        if (mesh == null) {
            loadFull(context,source,strokes)
            return
        }
        val native = MeshResource.createWithMeshModel(mesh,name="nook_miniature").also { miniatureMesh=it; it.toGlobal() }
        val mount = Entity()
        artwork.addChild(mount)
        miniature = mount
        val model = ModelEntity(native,shell.previewInk)
        mount.addChild(model)
        fit(context,mount,model)
        lazyDrawing = source
        Log.i("OpenBrushNook","instance=$instance miniature strokes=${strokes.size} triangles=${mesh.triangleIndices.size/3}")
    }

    /** Prepare detail before the hinges start, keeping repeated open/fold actions on one mount. */
    suspend fun prepareOpen(context: Context, onNewDetail: (Entity) -> Unit = {}) {
        val source = lazyDrawing ?: return
        detailLock.withLock {
            releaseJob?.cancel()
            if (fullMount == null) {
                try {
                    loadFull(context,source)
                    onNewDetail(requireNotNull(fullMount))
                } catch (e: Exception) { releaseDetail(); throw e }
            }
            fullMount?.enabled = true
            miniature?.enabled = false
        }
    }

    fun folded() {
        val preview = miniature ?: return
        preview.enabled = true
        fullMount?.enabled = false
        releaseJob?.cancel()
        releaseJob = lifetime.launch {
            delay(15_000)
            releaseDetail()
            Log.i("OpenBrushNook","instance=$instance released idle drawing detail")
        }
    }

    private fun releaseDetail() {
        renderer?.close()
        renderer = null
        fullMount?.takeIf { it.valid }?.destroy()
        fullMount = null
    }

    private suspend fun loadFull(context: Context, source: ArtworkWindowSource, strokesSnapshot: List<PaintStroke>? = null) {
        val mount = Entity()
        artwork.addChild(mount)
        fullMount = mount
        // Hide uncentred source coordinates until the complete visual bounds are known.
        mount.enabled = false
        val model = when (source) {
            is ArtworkWindowSource.Model -> {
                val file = File(source.artwork.path)
                check(file.isFile) { context.getString(R.string.nook_missing) }
                val loaded = Entity.loadFrom(Source.file(file))
                if (closed) {
                    if (loaded.valid) loaded.destroy()
                    throw CancellationException("Book closed")
                }
                mount.addChild(loaded)
                BrushMaterialRuntime.apply(loaded, importedMaterials)
                loaded
            }
            is ArtworkWindowSource.Drawing -> {
                check(com.openbrush.picoviewer.data.DrawingWorkspaceFiles(context).exists(source.id)) {
                    context.getString(R.string.nook_missing)
                }
                val (strokes, brushes) = readDrawingPreview(context, source.id, strokesSnapshot)
                if (closed) throw CancellationException("Book closed")
                val drawing = Entity()
                mount.addChild(drawing)
                val rendered = CompletableDeferred<Int>()
                renderer = StrokeRenderer(drawing, brushes, { BrushAudioFrame.SILENT },
                    onRendered = { rendered.complete(it) },
                    onError = { rendered.completeExceptionally(IllegalStateException(it)) }
                ).also {
                    it.pauseAnimations()
                    it.offer(strokes)
                }
                val triangles = rendered.await()
                check(triangles > 0) { context.getString(R.string.no_visible_ink) }
                Log.i("OpenBrushNook","instance=$instance strokes=${strokes.size} triangles=$triangles")
                drawing
            }
        }
        if (closed) throw CancellationException("Book closed")
        fit(context,mount,model)
    }

    private fun fit(context: Context, mount: Entity, model: Entity) {
        val bounds = model.getVisualBounds(relativeTo = mount, recursive = true)
        fun Vector3.local() = V3(x, y, z)
        val fit = checkNotNull(NookArtworkFit.from(bounds.center.local(), bounds.halfExtent.local())) {
            context.getString(R.string.nook_invalid_bounds)
        }
        val (x, y, z) = fit.offset
        transform(mount).setScaleVector(Vector3(fit.scale)).setPosition(Vector3(x,y,z))
        mount.enabled = true
        Log.i("OpenBrushNook","instance=$instance fitted=$bounds scale=${fit.scale} content=${model.id}")
    }

    fun ownsHit(hit: Entity?): Boolean {
        var current = hit
        while (current != null && current.valid) {
            if (current.id == root.id) return true
            current = current.getParent()
        }
        return false
    }

    fun applyPose() {
        val pose = motion.pose()
        val y = Vector3(0f,1f,0f)
        transform(left).setQuaternion(rotation(-pose.hingeDegrees,y))
        transform(right).setQuaternion(rotation(pose.hingeDegrees,y))
        transform(artwork).setPosition(Vector3(0f,0f,pose.forwardMeters))
            .setScaleVector(Vector3(pose.scale)).setQuaternion(rotation(pose.yawDegrees,y))
    }

    suspend fun animateTransition() {
        val start = androidx.compose.runtime.withFrameNanos { it }
        var last = start
        val intervals = mutableListOf<Long>()
        while (motion.isMoving) androidx.compose.runtime.withFrameNanos { now ->
            intervals += now-last
            last = now
            motion.advance(now-start)
            applyPose()
        }
        if (intervals.isNotEmpty()) {
            intervals.sort()
            val p95 = intervals[(intervals.size*95+99)/100-1] / 1_000_000.0
            Log.i("OpenBrushNook","instance=$instance state=${motion.state} composeFrames=${intervals.size} elapsedMs=${(last-start)/1_000_000} p95IntervalMs=$p95 maxIntervalMs=${intervals.last()/1_000_000.0}")
        }
        if (motion.state == com.openbrush.picoviewer.domain.nook.NookState.CLOSED) folded()
        logState()
    }

    fun logState() {
        Log.i("OpenBrushNook","instance=$instance state=${motion.state} pose=${motion.pose()} artwork=${artwork.id}")
    }

    override fun close() {
        if (closed) return
        closed = true
        lifetime.cancel()
        renderer?.close()
        if (root.valid) root.destroy()
        miniatureMesh?.close()
        importedMaterials.forEach { it.close() }
        hitShape?.close()
        physics?.close()
        shell.release()
        Log.i("OpenBrushNook","disposed instance=$instance")
    }
}
