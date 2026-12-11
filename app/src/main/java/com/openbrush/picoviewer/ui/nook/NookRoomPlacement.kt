package com.openbrush.picoviewer.ui.nook

import android.content.Context
import android.util.AtomicFile
import android.util.Log
import com.pico.spatial.tracking.hmd.HMDTrackingProvider
import com.pico.spatial.tracking.hmd.HMDTrackingData
import com.pico.spatial.tracking.DataProvider
import com.openbrush.picoviewer.R
import com.openbrush.picoviewer.domain.drawing.V3
import com.openbrush.picoviewer.domain.nook.NookSupportSurface
import com.pico.spatial.core.ecs.*
import com.pico.spatial.core.math.*
import com.pico.spatial.sense.base.AnchorUpdate
import com.pico.spatial.sense.base.TrackingState
import com.pico.spatial.sense.plane.*
import com.pico.spatial.sense.world.*
import kotlinx.coroutines.*
import java.io.File
import java.util.UUID
import kotlin.math.abs
import kotlin.math.atan2

/** Operates only inside the mixed Stage. Null in entity conversions denotes that Stage's frame. */
internal class NookRoomPlacement(context: Context, id: String, private val book: Entity,
    private val head: NookRoomHead, private val scope: CoroutineScope, private val status: (Int) -> Unit) {
    private val ledger = anchorFile(context,id)
    private var following: UUID? = null

    companion object {
        private fun anchorFile(context: Context,id: String) =
            AtomicFile(File(context.noBackupFilesDir, "nook-room/${UUID.fromString(id)}.anchor"))

        private fun stored(file: AtomicFile): UUID? {
            if (!file.baseFile.isFile && !File(file.baseFile.path+".bak").isFile) return null
            return UUID.fromString(file.openRead().bufferedReader().use { it.readText() })
        }

        suspend fun locatedPeers(context: Context, ids: List<String>): Map<String,WorldAnchor> {
            val saved = withContext(Dispatchers.IO) {
                ids.mapNotNull { id -> runCatching { stored(anchorFile(context,id)) }.getOrNull()?.let { id to it } }.toMap()
            }
            if (saved.isEmpty()) return emptyMap()
            val result = WorldTrackingManager.loadAnchor(saved.values.toTypedArray())
            val anchors = (result as? WorldTrackingResult.Success)?.data.orEmpty().associateBy { it.anchorUUID }
            return saved.mapNotNull { (id,uuid) -> anchors[uuid]?.let { id to it } }.toMap()
        }
    }
    private val transform get() = requireNotNull(book.components[TransformComponent::class.java])
    private val parent get() = requireNotNull(book.getParent())
    private val identity = Quat(0f,0f,0f,1f)
    private var closed = false
    private var updates: com.pico.spatial.core.lifecycle.Cancellable? = null

    private fun apply(anchor: WorldAnchor) {
        val pose = anchor.transform
        transform.setPosition(parent.convertPositionFrom(pose.position,null))
            .setQuaternion(parent.convertRotationFrom(pose.quaternion,null))
    }

    suspend fun restore(located: WorldAnchor? = null) {
        updates = WorldTrackingManager.subscribeAnchorUpdate { event ->
            scope.launch(Dispatchers.Main.immediate) {
                if (closed || following != event.anchor.anchorUUID) return@launch
                if (event.event == AnchorUpdate.Event.REMOVED) {
                    following = null
                    status(R.string.room_lost)
                } else apply(event.anchor)
            }
        }
        if (located != null) {
            apply(located)
            following = located.anchorUUID
            status(R.string.room_restored)
            return
        }
        val id = stored(ledger) ?: return
        val result = WorldTrackingManager.loadAnchor(arrayOf(id))
        val anchor = (result as? WorldTrackingResult.Success)?.data?.firstOrNull { it.anchorUUID == id }
        if (closed) return
        if (anchor != null) {
            apply(anchor)
            following = id
            status(R.string.room_restored)
        } else status(R.string.room_lost)
    }

    /** Pick an unoccupied initial spot near the user. Saved poses and other books never move. */
    fun leaveRoomForPeers(anchors: Collection<WorldAnchor>) {
        if (following != null || anchors.isEmpty() || head.tracked == null) return
        val center = book.convertPositionTo(Vector3.ZERO,null)
        val right = book.convertRotationTo(identity,null).rotateVector(Vector3(1f,0f,0f))
        fun clear(at: Vector3) = anchors.none {
            val other = it.transform.position
            abs(other.y-at.y) < .29f && Math.hypot((other.x-at.x).toDouble(),(other.z-at.z).toDouble()) < .31
        }
        if (clear(center)) return
        for (step in listOf(1,-1,2,-2)) {
            val candidate = center+right*(step*.34f)
            if (clear(candidate)) {
                transform.setPosition(parent.convertPositionFrom(candidate,null))
                return
            }
        }
    }

    fun bringHere() {
        val pose = head.tracked?.hmdPose
        if (pose == null) {
            status(R.string.room_head_pending)
            return
        }
        val target = pose.position + pose.rotation.rotateVector(Vector3(0f,-.05f,-.70f))
        val front = pose.rotation.rotateVector(Vector3(0f,0f,1f))
        val orientation = Quat(rotAngle=atan2(front.x,front.z),rotAxis=Vector3(0f,1f,0f))
        following = null
        transform.setPosition(parent.convertPositionFrom(target,null))
            .setQuaternion(parent.convertRotationFrom(orientation,null))
        Log.i("OpenBrushRoom","Manual book center=$target head=${pose.position} local=${transform.position}")
        status(R.string.room_manual)
    }

    fun move(delta: Vector3) {
        if (!delta.x.isFinite() || !delta.y.isFinite() || !delta.z.isFinite()) return
        following = null
        transform.setPosition(transform.position + delta)
        status(R.string.room_manual)
    }

    fun turn() {
        following = null
        transform.setQuaternion(transform.quaternion * Quat(rotAngle=Math.PI.toFloat()/4,rotAxis=Vector3(0f,1f,0f)))
        status(R.string.room_manual)
    }

    suspend fun align() {
        val startedHere = PlaneTrackingManager.state != TrackingState.RUNNING
        try {
            if (startedHere) PlaneTrackingManager.start()
            val origin = book.convertPositionTo(Vector3.ZERO,null)
            val center = V3(origin.x,origin.y,origin.z)
            val front = book.convertRotationTo(identity,null).rotateVector(Vector3(0f,0f,1f))
            val yaw = atan2(front.x,front.z)
            // A newly started provider may deliver its first mesh on a later frame.
            var height: Float? = null
            repeat(5) {
                if (height == null) {
                    if (it > 0) delay(180)
                    height = PlaneTrackingManager.loadAllAnchors().orEmpty()
                        .filter { plane -> plane.planeOrientation == PlaneOrientation.HORIZONTAL_UPWARD }
                        .mapNotNull { plane ->
                            val pose = plane.transform
                            val vertices = plane.vertices.map { v ->
                                val scaled = Vector3(v.x*pose.scale.x,v.y*pose.scale.y,v.z*pose.scale.z)
                                val p = pose.position + pose.quaternion.rotateVector(scaled)
                                V3(p.x,p.y,p.z)
                            }
                            NookSupportSurface(vertices,plane.indices).supportHeight(center,yaw)
                        }.minByOrNull { y -> abs(y + NookSupportSurface.HALF_HEIGHT - origin.y) }
                }
            }
            val surface = height
            if (surface == null) status(R.string.room_no_surface) else {
                following = null
                transform.setPosition(parent.convertPositionFrom(Vector3(origin.x,surface+NookSupportSurface.HALF_HEIGHT,origin.z),null))
                status(R.string.room_aligned)
            }
        } finally { if (startedHere) PlaneTrackingManager.stop() }
    }

    suspend fun pin() {
        val old = stored(ledger)
        val result = WorldTrackingManager.createAnchor(book.convertPositionTo(Vector3.ZERO,null),
            book.convertRotationTo(identity,null).toEulerAngles(),"OpenBrush book")
        val anchor = (result as? WorldTrackingResult.Success)?.data
        if (anchor == null) {
            Log.w("OpenBrushRoom","World anchor creation returned $result")
            status(R.string.room_pin_failed)
            return
        }
        // A failed record write must leave the previous anchor recoverable.
        val id = anchor.anchorUUID
        try {
            ledger.baseFile.parentFile?.mkdirs()
            val stream = ledger.startWrite()
            try {
                stream.write(id.toString().toByteArray(Charsets.UTF_8))
                ledger.finishWrite(stream)
            } catch (e: Exception) { ledger.failWrite(stream); throw e }
        } catch (e: Exception) {
            withContext(NonCancellable) { WorldTrackingManager.removeAnchor(id) }
            throw e
        }
        if (!closed) {
            following = id
            status(R.string.room_pinned)
        }
        if (old != null && old != id) WorldTrackingManager.removeAnchor(old)
    }

    fun close() {
        if (closed) return
        closed = true
        updates?.cancel()
    }
}

/** One HMD provider for every book in the Stage. */
internal class NookRoomHead : AutoCloseable {
    private val provider = HMDTrackingProvider()
    @Volatile var tracked: HMDTrackingData? = null
        private set
    private val listener = DataProvider.DataListener<HMDTrackingData> { tracked = it }

    suspend fun start() {
        provider.addListener(listener)
        provider.start()
        withTimeoutOrNull(1800) { while (tracked == null) delay(25) }
    }

    override fun close() {
        provider.removeListener(listener)
        provider.stop()
        tracked = null
    }
}
