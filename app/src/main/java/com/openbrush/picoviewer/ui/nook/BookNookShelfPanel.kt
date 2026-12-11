package com.openbrush.picoviewer.ui.nook

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.openbrush.picoviewer.R
import com.openbrush.picoviewer.data.BookNookShelf
import com.openbrush.picoviewer.data.DrawingWorkspaceFiles
import com.pico.spatial.ui.design.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun BookNookShelfPanel(shelf: BookNookShelf, workspaces: DrawingWorkspaceFiles,
    onRepair: (String, Boolean) -> Unit, onOpen: (BookNookShelf.Entry?, Boolean) -> Unit,
    onBack: () -> Unit, openError: String?) {
    val revision by BookNookShelf.revision.collectAsState()
    var entries by remember { mutableStateOf<List<BookNookShelf.Entry>>(emptyList()) }
    var missing by remember { mutableStateOf(emptySet<String>()) }
    var loadError by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(shelf, revision) {
        try {
            val result = withContext(Dispatchers.IO) {
                val books = shelf.entries()
                books to books.filter { book ->
                    book.workspaceId?.let { !workspaces.exists(it) } ?: (shelf.fileFor(book)?.isFile == false)
                }.map { it.id }.toSet()
            }
            entries = result.first
            missing = result.second
            loadError = null
        }
        catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (e: Exception) { loadError = e.localizedMessage }
    }
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment=Alignment.CenterVertically) {
            Text(stringResource(R.string.nook_gallery), Modifier.weight(1f), style=PicoTheme.typography.titleLarge)
            Button(onClick=onBack) { Text(stringResource(R.string.back_library)) }
        }
        Button(onClick={ onOpen(null, false) }) { Text(stringResource(R.string.nook_demo)) }
        if (entries.isEmpty()) Text(stringResource(R.string.nook_shelf_hint))
        (loadError ?: openError)?.let { Text(it, color=PicoTheme.colorScheme.error) }
        LazyColumn(verticalArrangement=Arrangement.spacedBy(6.dp)) {
            items(entries, key={it.id}) { entry ->
                Row(Modifier.fillMaxWidth(), verticalAlignment=Alignment.CenterVertically) {
                    Text(entry.title, Modifier.weight(1f), maxLines=1, overflow=TextOverflow.Ellipsis)
                    if (entry.id in missing) {
                        Button(onClick={ onRepair(entry.id, false) }) { Text(stringResource(R.string.nook_relink)) }
                        Button(onClick={ onRepair(entry.id, true) }) { Text(stringResource(R.string.import_folder)) }
                    }
                    if (entry.id !in missing) Button(onClick={ onOpen(entry,true) }) { Text(stringResource(R.string.room_place)) }
                    Button(onClick={ onOpen(entry,false) }) { Text(stringResource(R.string.open)) }
                }
            }
        }
    }
}
