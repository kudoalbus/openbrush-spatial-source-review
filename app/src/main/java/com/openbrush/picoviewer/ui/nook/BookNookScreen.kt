package com.openbrush.picoviewer.ui.nook

import android.os.Bundle
import java.io.File
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.openbrush.picoviewer.data.BookNookShelf
import android.util.Log
import com.openbrush.picoviewer.data.DrawingWorkspaceFiles
import com.openbrush.picoviewer.ui.viewer.components.ArtworkWindowSource
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.openbrush.picoviewer.R
import com.openbrush.picoviewer.domain.nook.NookState
import com.openbrush.picoviewer.ui.viewer.components.ArtworkWindowLayout
import com.openbrush.picoviewer.ui.viewer.components.ControlSurface
import com.pico.spatial.ui.design.*
import com.pico.spatial.ui.foundation.content.SpatialView
import com.pico.spatial.ui.foundation.gesture.detectSpatialTapGesture
import com.pico.spatial.ui.platform.containers.LocalSpatialNavigator
import kotlinx.coroutines.CancellationException

@Composable
fun BookNookScreen(bundle: Bundle?) {
    val instance = bundle?.getString("instance") ?: "restored-nook"
    val selection = remember(bundle) {
        runCatching {
            if (bundle != null && (bundle.containsKey("artwork") || bundle.containsKey(DrawingWorkspaceFiles.WORKSPACE_ID)))
                ArtworkWindowSource.from(bundle) else null
        }
    }
    val source = selection.getOrNull()
    val title = when (source) {
        is ArtworkWindowSource.Model -> source.artwork.name
        is ArtworkWindowSource.Drawing -> source.title
        null -> stringResource(R.string.nook_title)
    }
    val context = LocalContext.current
    val navigator = LocalSpatialNavigator.current
    val scope = rememberCoroutineScope()
    var saved by remember(instance) { mutableStateOf(bundle?.getBoolean("onShelf") == true) }
    var saving by remember(instance) { mutableStateOf(false) }
    var saveError by remember(instance) { mutableStateOf<String?>(null) }
    var scene by remember(instance) { mutableStateOf<BookNookManager?>(null) }
    var state by remember(instance) { mutableStateOf(NookState.CLOSED) }
    var ready by remember(instance) { mutableStateOf(false) }
    var failure by remember(instance) { mutableStateOf<String?>(null) }
    DisposableEffect(instance) { onDispose { scene?.close(); scene = null } }

    var preparing by remember(instance) { mutableStateOf(false) }
    fun toggle() {
        val manager = scene ?: return
        if (!ready || preparing || manager.motion.isMoving) return
        preparing = true
        scope.launch {
            try {
                if (manager.motion.state == NookState.CLOSED) manager.prepareOpen(context)
                failure = null
                if (manager.motion.toggle()) {
                    state = manager.motion.state
                    manager.logState()
                }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { failure = context.getString(R.string.nook_content_error,e.localizedMessage.orEmpty()) }
            finally { preparing = false }
        }
    }
    LaunchedEffect(scene, state) {
        val manager = scene ?: return@LaunchedEffect
        if (!manager.motion.isMoving) return@LaunchedEffect
        manager.animateTransition()
        state = manager.motion.state
    }

    ArtworkWindowLayout(instance, Modifier.fillMaxSize(), model = {
        SpatialView(Modifier.fillMaxSize().pointerInput(scene) {
            detectSpatialTapGesture(context) { tap -> if (scene?.ownsHit(tap.targetEntity) == true) toggle() }
        }, initial = { content, _ ->
            val manager = BookNookManager(instance)
            try {
                content.addEntity(manager.root)
                scene = manager
                val selected = selection.getOrThrow()
                manager.build(withOrrery = selected == null)
                if (selected != null) {
                    try {
                        manager.load(context, selected)
                    } catch (e: CancellationException) { throw e }
                    catch (e: Exception) {
                        failure = context.getString(R.string.nook_content_error, e.localizedMessage.orEmpty())
                        Log.e("OpenBrushNook", "Content unavailable for $instance", e)
                    }
                }
                ready = failure == null
                manager.logState()
            } catch (e: CancellationException) {
                manager.close()
                throw e
            } catch (e: Exception) {
                manager.close()
                scene = null
                failure = e.localizedMessage ?: context.getString(R.string.nook_failed)
                Log.e("OpenBrushNook","Book initialization failed",e)
            }
        })
    }, controls = {
        ControlSurface {
            Row(Modifier.fillMaxWidth(), horizontalArrangement=Arrangement.spacedBy(8.dp),
                verticalAlignment=Alignment.CenterVertically) {
                Text(title, modifier=Modifier.weight(1f), maxLines=1,
                    overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    style=PicoTheme.typography.titleMedium, color=PicoTheme.colorScheme.labelPrimary)
                Button(onClick={
                    saving = true
                    scope.launch {
                        try {
                            withContext(Dispatchers.IO) {
                                val shelf = BookNookShelf(File(context.filesDir, "book-nook-shelf"))
                                shelf.save(instance, title, (source as? ArtworkWindowSource.Drawing)?.id,
                                    (source as? ArtworkWindowSource.Model)?.artwork?.path?.let(::File))
                            }
                            saved = true
                            saveError = null
                        } catch (e: CancellationException) { throw e }
                        catch (e: Exception) { saveError = e.localizedMessage }
                        finally { saving = false }
                    }
                }, enabled=ready && !saved && !saving) {
                    Text(stringResource(if (saved) R.string.nook_saved else R.string.nook_save))
                }
                Button(onClick=::toggle, enabled=ready && !preparing && state in listOf(NookState.OPEN,NookState.CLOSED)) {
                    Text(stringResource(when(state) {
                        NookState.CLOSED -> R.string.nook_open
                        NookState.OPENING -> R.string.nook_opening
                        NookState.OPEN -> R.string.nook_fold
                        NookState.CLOSING -> R.string.nook_closing
                    }))
                }
                Button(onClick={ navigator.closeWindowContainer() }) { Text(stringResource(R.string.close)) }
            }
            Box(Modifier.height(56.dp), contentAlignment=Alignment.CenterStart) {
                if ((failure ?: saveError) != null) Text((failure ?: saveError).orEmpty(),color=PicoTheme.colorScheme.error)
                else if (!ready || preparing) Text(stringResource(R.string.building_preview))
                else if (state == NookState.OPEN) {
                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        Button(onClick={scene?.run { motion.turn(); applyPose() }}) { Text(stringResource(R.string.nook_rotate)) }
                        Button(onClick={scene?.run { motion.resize(-.15f); applyPose() }}) { Text("−") }
                        Button(onClick={scene?.run { motion.resize(.15f); applyPose() }}) { Text("+") }
                        Button(onClick={scene?.run { motion.resetView(); applyPose() }}) { Text(stringResource(R.string.nook_reset)) }
                    }
                }
            }
        }
    })
}
