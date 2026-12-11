package com.openbrush.picoviewer.data

import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONObject

/** PICO-local shelf. Spatial anchors and portable manifests are separate concerns. */
internal class BookNookShelf(private val directory: File) {
    data class Entry(val id: String, val title: String, val workspaceId: String?, val model: String?)

    private val records = File(directory, "books")
    private val assets = File(directory, "assets")

    fun entries(): List<Entry> = records.listFiles().orEmpty()
        .filter { it.extension == "json" }
        .sortedByDescending(File::lastModified)
        .map { file ->
            val value = JSONObject(file.readText())
            Entry(file.nameWithoutExtension, value.getString("title"),
                value.optString("workspace").takeIf(String::isNotEmpty),
                value.optString("model").takeIf(String::isNotEmpty))
        }

    fun fileFor(entry: Entry): File? = entry.model?.let {
        require(MODEL.matches(it))
        File(assets, it)
    }

    fun save(id: String, title: String, workspaceId: String?, preparedModel: File?): Entry {
        require(UUID.fromString(id).toString() == id)
        require(workspaceId == null || preparedModel == null)
        val model = preparedModel?.let(::retain)
        val json = JSONObject().put("version",1).put("title",title)
            .put("workspace",workspaceId).put("model",model)
        replace(records, "$id.json") { it.writeText(json.toString()) }
        changes.update { it + 1 }
        return Entry(id, title, workspaceId, model)
    }

    private fun retain(source: File): String {
        val extension = source.extension.lowercase()
        require(extension in setOf("glb","usdz"))
        assets.mkdirs()
        val temp = File.createTempFile("saving-", ".tmp", assets)
        try {
            val digest = MessageDigest.getInstance("SHA-256")
            source.inputStream().use { input ->
                java.security.DigestInputStream(input, digest).use { stream ->
                    temp.outputStream().use { out -> stream.copyTo(out); out.fd.sync() }
                }
            }
            val name = digest.digest().joinToString("") { "%02x".format(it) } + "." + extension
            val target = File(assets, name)
            if (!target.isFile) move(temp, target)
            return name
        } finally { temp.delete() }
    }

    private fun replace(folder: File, name: String, write: (File) -> Unit) {
        folder.mkdirs()
        val staging = File.createTempFile("saving-", ".tmp", folder)
        try {
            write(staging)
            move(staging, File(folder,name))
        } finally { staging.delete() }
    }

    private fun move(from: File, to: File) {
        Files.move(from.toPath(), to.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
    }

    companion object {
        private val MODEL = Regex("[a-f0-9]{64}\\.(glb|usdz)")
        private val changes = MutableStateFlow(0L)
        val revision = changes.asStateFlow()
    }
}
