package com.openbrush.picoviewer.data

import com.openbrush.picoviewer.domain.drawing.PaintStroke
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Writes immutable snapshots serially. Once exit is queued, later autosaves cannot replace it. */
internal class WorkspaceSaver(
    write: (List<PaintStroke>) -> Unit,
    io: CoroutineDispatcher = Dispatchers.IO,
    callbacks: CoroutineDispatcher = Dispatchers.Main,
    report: (Int, Boolean, Result<Unit>) -> Unit
) {
    private data class Request(val strokes: List<PaintStroke>, val exit: Boolean)
    private val queue = Channel<Request>(Channel.CONFLATED)
    private var leaving = false
    init {
        CoroutineScope(io).launch {
            for (request in queue) {
                val result = runCatching { write(request.strokes) }
                withContext(callbacks) {
                    if (request.exit && result.isFailure) synchronized(this@WorkspaceSaver) { leaving = false }
                    report(request.strokes.size, request.exit, result)
                }
            }
        }
    }

    @Synchronized fun save(strokes: List<PaintStroke>, exit: Boolean) {
        if (!leaving && queue.trySend(Request(strokes,exit)).isSuccess) leaving = exit
    }

    fun close() { queue.close() } // let the final snapshot drain on stage disposal
}
