package com.openbrush.picoviewer.ui.nook

import android.os.Bundle
import java.io.File
import com.openbrush.picoviewer.data.BookNookShelf
import com.openbrush.picoviewer.domain.model.Artwork
import com.pico.spatial.sense.world.WorldAnchor
import com.pico.spatial.ui.foundation.gesture.detectSpatialTapGesture
import android.util.Log
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.openbrush.picoviewer.LIBRARY_WINDOW
import com.openbrush.picoviewer.R
import com.openbrush.picoviewer.data.DrawingWorkspaceFiles
import com.openbrush.picoviewer.domain.nook.NookState
import com.openbrush.picoviewer.ui.viewer.components.ArtworkWindowSource
import com.openbrush.picoviewer.ui.viewer.components.ControlSurface
import com.openbrush.picoviewer.ui.viewer.components.ArtworkLightingRuntime
import com.pico.spatial.core.container.SpatialViewContent
import com.pico.spatial.core.ecs.*
import com.pico.spatial.core.ecs.anchor.AnchorTarget
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.ui.design.*
import com.pico.spatial.ui.foundation.content.SpatialView
import com.pico.spatial.ui.foundation.gesture.TargetEntity
import com.pico.spatial.ui.foundation.gesture.detectSpatialTransformGesture
import com.pico.spatial.ui.platform.containers.LocalSpatialNavigator
import kotlinx.coroutines.*

private class RoomBook(val id: String, val title: String, val manager: BookNookManager) : AutoCloseable {
    lateinit var placement: NookRoomPlacement
    var message by mutableIntStateOf(R.string.building_preview)
    var error by mutableStateOf<String?>(null)
    var ready by mutableStateOf(false)
    var contentLoaded by mutableStateOf(false)
    var preparing by mutableStateOf(false)
    override fun close() {
        if (::placement.isInitialized) placement.close()
        manager.close()
    }
}

@Composable
internal fun NookRoomScreen(bundle: Bundle?) {
    val context = LocalContext.current
    val navigator = LocalSpatialNavigator.current
    val scope = rememberCoroutineScope()
    val id = bundle?.getString("instance")
    val books = remember { mutableStateListOf<RoomBook>() }
    var selected by remember { mutableStateOf<RoomBook?>(null) }
    val book = selected?.manager
    val placement = selected?.placement
    val head = remember { NookRoomHead() }
    var disposed by remember { mutableStateOf(false) }
    var content by remember { mutableStateOf<SpatialViewContent?>(null) }
    var camera by remember { mutableStateOf<Entity?>(null) }
    var lighting by remember { mutableStateOf<ArtworkLightingRuntime?>(null) }
    var origin by remember { mutableStateOf<Entity?>(null) }
    var state by remember { mutableStateOf(NookState.CLOSED) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(true) }

    DisposableEffect(Unit) {
        onDispose {
            disposed = true
            books.forEach { it.close() }
            books.clear()
            head.close()
            origin?.takeIf { it.valid }?.destroy()
            lighting?.close()
            camera?.takeIf { it.valid }?.destroy()
        }
    }
    fun command(failed: Int, action: suspend NookRoomPlacement.() -> Unit) {
        val current = selected ?: return
        if (busy) return
        busy = true
        scope.launch {
            try { current.placement.action() }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                Log.w("OpenBrushRoom", "Placement action failed", e)
                current.message = failed
            } finally { busy = false }
        }
    }

    fun select(item: RoomBook) {
        if (busy || book?.motion?.isMoving == true || !item.ready) return
        selected = item
        state = item.manager.motion.state
        Log.i("OpenBrushRoom","Selected book=${item.id} state=$state")
    }

    fun toggle() {
        val current = selected ?: return
        val manager = current.manager
        if (busy || !current.contentLoaded || manager.motion.isMoving) return
        current.error = null
        current.preparing = manager.motion.state == NookState.CLOSED
        busy = true
        scope.launch {
            try {
                if (manager.motion.state == NookState.CLOSED)
                    manager.prepareOpen(context) { lighting?.attachModel(it, followLightSwitch=false) }
                if (manager.motion.toggle()) state = manager.motion.state
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { current.error = context.getString(R.string.nook_content_error,e.localizedMessage.orEmpty()) }
            finally {
                current.preparing = false
                busy = false
            }
        }
    }

    LaunchedEffect(selected,state) {
        val manager = book ?: return@LaunchedEffect
        if (!manager.motion.isMoving) return@LaunchedEffect
        manager.animateTransition()
        state = manager.motion.state
    }

    SpatialView(Modifier.fillMaxSize().pointerInput(placement, busy, state) {
        val room = placement ?: return@pointerInput
        val view = content ?: return@pointerInput
        val manager = book ?: return@pointerInput
        if (busy || state != NookState.CLOSED) return@pointerInput
        detectSpatialTransformGesture(context, targetedToEntity=TargetEntity.any { manager.ownsHit(it) }) { gesture ->
            val delta = gesture.dragAmount
            val parent = manager.root.getParent() ?: return@detectSpatialTransformGesture
            val zero = view.convertPosition(Vector3.ZERO, ViewCoordinateSpace.Local, parent)
            val point = view.convertPosition(Vector3(delta.x,delta.y,delta.z), ViewCoordinateSpace.Local, parent)
            room.move(point-zero)
        }
    }.pointerInput(busy,state,selected) {
        if (!busy) detectSpatialTapGesture(context) { tap ->
            books.firstOrNull { it.ready && it.manager.ownsHit(tap.targetEntity) }?.let { item ->
                if (item !== selected) select(item) else toggle()
            }
        }
    }, attachments={
        AttachmentPanel("NookRoomControls", size=IntSize(1240,350)) {
            ControlSurface {
                val active = selected
                Text(listOfNotNull(active?.title, error ?: active?.error ?: stringResource(if (active?.preparing == true) R.string.building_preview else active?.message ?: R.string.building_preview)).joinToString(" · "), maxLines=2)
                val adjust = placement != null && !busy && state == NookState.CLOSED
                Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                    Button(onClick={ placement?.bringHere() }, enabled=adjust) { Text(stringResource(R.string.room_here)) }
                    Button(onClick={ placement?.turn() }, enabled=adjust) { Text(stringResource(R.string.nook_rotate)) }
                    Button(onClick={ command(R.string.room_no_surface) { align() } }, enabled=adjust) { Text(stringResource(R.string.room_align)) }
                    Button(onClick={ command(R.string.room_pin_failed) { pin() } }, enabled=adjust) { Text(stringResource(R.string.room_pin)) }
                }
                Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                    val available = books.filter { it.ready }
                    if (available.size > 1) Button(onClick={
                        select(available[(available.indexOf(active)+1)%available.size])
                    }, enabled=!busy && book?.motion?.isMoving != true) { Text(stringResource(R.string.room_next_book)) }
                    Button(onClick=::toggle, enabled=active?.contentLoaded == true && !busy && book?.motion?.isMoving != true) {
                        Text(stringResource(if (state == NookState.CLOSED || state == NookState.OPENING) R.string.nook_open else R.string.nook_fold))
                    }
                    Button(onClick={ scope.launch { navigator.restoreWindowContainer(LIBRARY_WINDOW); navigator.closeStage() } }) {
                        Text(stringResource(R.string.back_library))
                    }
                }
            }
        }
    }, initial={view,attachments ->
        content = view
        try {
            val cameraAnchor = AnchorEntity(AnchorTarget.createCameraTarget())
            camera = cameraAnchor
            view.addEntity(cameraAnchor)
            val panel = requireNotNull(attachments.entity("NookRoomControls"))
            cameraAnchor.addChild(panel)
            val panelWidth = panel.getVisualBounds(relativeTo=panel, recursive=true).size.x
            val panelTransform = requireNotNull(panel.components[TransformComponent::class.java])
            panelTransform.setPosition(Vector3(0f,-.37f,-.86f))
            if (panelWidth > 0f) panelTransform.setScaleVector(Vector3(.65f/panelWidth))
            val roomOrigin = Entity()
            origin = roomOrigin
            view.addEntity(roomOrigin)
            val instance = requireNotNull(id)
            head.start()

            suspend fun addBook(key: String, title: String, source: ArtworkWindowSource?, located: WorldAnchor?): RoomBook {
                val manager = BookNookManager(key)
                val item = RoomBook(key,title,manager)
                try {
                    roomOrigin.addChild(manager.root)
                    item.placement = NookRoomPlacement(context,key,manager.root,head,scope) {
                        item.message = it
                        Log.i("OpenBrushRoom","instance=$key ${context.resources.getResourceEntryName(it)}")
                    }
                    books.add(item)
                    manager.root.enabled = false
                    manager.build(withOrrery = source == null)
                    if (located == null) item.placement.bringHere()
                    try {
                        if (withTimeoutOrNull(4500) { item.placement.restore(located); true } != true)
                            item.message = R.string.room_lost
                    } catch (e: CancellationException) { throw e }
                    catch (e: Exception) { item.message = R.string.room_lost; Log.w("OpenBrushRoom","Restore failed for $key",e) }
                    manager.root.enabled = true
                    try {
                        if (source != null) manager.load(context,source)
                        item.contentLoaded = true
                    } catch (e: CancellationException) { throw e }
                    catch (e: Exception) { item.error = context.getString(R.string.nook_content_error,e.localizedMessage.orEmpty()) }
                    item.ready = true
                    lighting?.attachModel(manager.root)
                    manager.logState()
                    return item
                } catch (e: Exception) {
                    books.remove(item)
                    item.close()
                    throw e
                }
            }

            val source = if (bundle.containsKey("artwork") || bundle.containsKey(DrawingWorkspaceFiles.WORKSPACE_ID))
                ArtworkWindowSource.from(bundle) else null
            val current = addBook(instance,bundle.getString("title") ?: context.getString(R.string.nook_title),source,null)
            selected = current
            val rig = ArtworkLightingRuntime("room-$instance")
            lighting = rig
            rig.initialize(roomOrigin,current.manager.root,current.manager.root,null,context.cacheDir)
            rig.select(false)

            val shelf = BookNookShelf(File(context.filesDir,"book-nook-shelf"))
            val peers = withContext(Dispatchers.IO) { shelf.entries().filter { it.id != instance } }
            val located = try {
                withTimeoutOrNull(5000) { NookRoomPlacement.locatedPeers(context,peers.map { it.id }) }.orEmpty()
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { Log.w("OpenBrushRoom","Other room anchors unavailable",e); emptyMap() }
            current.placement.leaveRoomForPeers(located.values)
            busy = false
            for (entry in peers) {
                val anchor = located[entry.id] ?: continue
                if (disposed) break
                try {
                    val peerSource = entry.workspaceId?.let { ArtworkWindowSource.Drawing(it,entry.title) }
                        ?: shelf.fileFor(entry)?.let { ArtworkWindowSource.Model(Artwork(it.path,entry.title,it.extension.uppercase(),"")) }
                    addBook(entry.id,entry.title,peerSource,anchor)
                } catch (e: CancellationException) { throw e }
                catch (e: Exception) { Log.w("OpenBrushRoom","Could not display peer ${entry.id}",e) }
            }
            Log.i("OpenBrushRoom","Displayed ${books.size} independent room books")
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) {
            error = context.getString(R.string.nook_content_error,e.localizedMessage.orEmpty())
            Log.e("OpenBrushRoom","Room initialization failed",e)
        }
    })
}
