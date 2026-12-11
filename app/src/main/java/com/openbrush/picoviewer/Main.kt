package com.openbrush.picoviewer
import androidx.compose.ui.unit.dp
import com.openbrush.picoviewer.ui.viewer.ViewerScreen
import com.openbrush.picoviewer.ui.viewer.ArtworkWindowScreen
import com.openbrush.picoviewer.ui.theme.ViewerTheme
import com.openbrush.picoviewer.ui.studio.StudioScreen
import com.openbrush.picoviewer.data.DrawingWorkspaceFiles
import com.pico.spatial.ui.foundation.dsl.*
import com.pico.spatial.ui.platform.resize.VolumeBasePanelType
import com.pico.spatial.ui.platform.LengthUnit
const val BOOK_NOOK_STAGE="OpenBrushNookRoom"
const val BOOK_NOOK_WINDOW="OpenBrushBookNook"
const val ARTWORK_WINDOW="OpenBrushArtwork"
const val LIBRARY_WINDOW="OpenBrushLibrary"
const val DRAWING_STAGE="OpenBrushDrawingStudio"
fun mainApp(scope:SpatialAppScope)=with(scope) {
    DefaultWindowContainer { ViewerTheme { ViewerScreen() } }
    Stage(id=BOOK_NOOK_STAGE) { ViewerTheme { com.openbrush.picoviewer.ui.nook.NookRoomScreen(bundle) } }
    Stage(id=DRAWING_STAGE) {
        ViewerTheme {
            StudioScreen(bundle?.getString(DrawingWorkspaceFiles.WORKSPACE_ID) ?: DrawingWorkspaceFiles.DEFAULT_ID)
        }
    }
    WindowContainer(
        id=BOOK_NOOK_WINDOW, form=Form.Volumetric,
        defaultSize=WindowContainerSize(.80f,.70f,.72f,LengthUnit.Meters),
        enableMaterialBackground=false, worldScale=WorldScale.Fixed,
        defaultVolumeBasePanelType=VolumeBasePanelType.None,
        placement={
            val anchor=containers.lastOrNull { it.id==BOOK_NOOK_WINDOW } ?: containers.firstOrNull { it.id==LIBRARY_WINDOW }
            anchor?.let { Placement.right(it,24.dp) } ?: Placement.none()
        }
    ) { ViewerTheme { com.openbrush.picoviewer.ui.nook.BookNookScreen(bundle) } }
    WindowContainer(
        id=ARTWORK_WINDOW,form=Form.Volumetric,
        defaultSize=WindowContainerSize(1.2f,1.2f,1.2f,LengthUnit.Meters),
        enableMaterialBackground=false,worldScale=WorldScale.Fixed,
        defaultVolumeBasePanelType=VolumeBasePanelType.None,
        placement={
            val anchor=containers.lastOrNull{it.id==ARTWORK_WINDOW} ?: containers.firstOrNull{it.id==LIBRARY_WINDOW}
            anchor?.let{Placement.right(it,24.dp)} ?: Placement.none()
        }
    ) { ViewerTheme { ArtworkWindowScreen(bundle) } }
}
