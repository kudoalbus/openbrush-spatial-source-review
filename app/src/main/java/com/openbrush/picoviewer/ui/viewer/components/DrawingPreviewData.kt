package com.openbrush.picoviewer.ui.viewer.components

import android.content.Context
import com.openbrush.picoviewer.data.BrushBookCatalogCodec
import com.openbrush.picoviewer.data.DrawingWorkspaceFiles
import com.openbrush.picoviewer.data.StudioBrushCatalog
import com.openbrush.picoviewer.domain.drawing.PaintStroke
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal data class DrawingPreviewData(val strokes: List<PaintStroke>, val brushes: StudioBrushCatalog)

internal suspend fun readDrawingPreview(context: Context, id: String, snapshot: List<PaintStroke>? = null): DrawingPreviewData = withContext(Dispatchers.IO) {
    val strokes = snapshot ?: DrawingWorkspaceFiles(context.applicationContext).read(id,forPreview=true)
    fun readAsset(path: String) = context.assets.open(path).bufferedReader().use { it.readText() }
    val book = BrushBookCatalogCodec.decode(readAsset("brush-library/catalog.json"))
    DrawingPreviewData(strokes, StudioBrushCatalog.load(book, ::readAsset))
}
