package com.usaginoyami.music.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import java.io.File

/**
 * Acha o arquivo .lrc de uma música.
 *  1) ao lado do arquivo (funciona em Android 10 ou menor);
 *  2) numa pasta escolhida pelo usuário (SAF), indexada pelo nome do arquivo.
 */
object LrcFinder {

    private fun baseName(fileName: String): String =
        fileName.substringBeforeLast('.', fileName).trim().lowercase()

    /** Varre a pasta escolhida e devolve nome-sem-extensão -> Uri do .lrc. */
    fun scan(context: Context, tree: Uri): Map<String, Uri> {
        val out = HashMap<String, Uri>()
        try {
            walk(context, tree, DocumentsContract.getTreeDocumentId(tree), out, 0)
        } catch (_: Throwable) {
        }
        return out
    }

    private fun walk(context: Context, tree: Uri, parentId: String, out: MutableMap<String, Uri>, depth: Int) {
        if (depth > 8 || out.size > 20000) return
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, parentId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE
        )
        val dirs = ArrayList<String>()
        try {
            context.contentResolver.query(children, projection, null, null, null)?.use { c ->
                while (c.moveToNext()) {
                    val id = c.getString(0) ?: continue
                    val name = c.getString(1) ?: continue
                    val mime = c.getString(2)
                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                        dirs.add(id)
                    } else if (name.endsWith(".lrc", ignoreCase = true)) {
                        val key = baseName(name)
                        if (!out.containsKey(key)) {
                            out[key] = DocumentsContract.buildDocumentUriUsingTree(tree, id)
                        }
                    }
                }
            }
        } catch (_: Throwable) {
        }
        for (d in dirs) walk(context, tree, d, out, depth + 1)
    }

    fun find(context: Context, song: Song, index: Map<String, Uri>): Lyrics? {
        // 1) arquivo ao lado da música
        if (song.path.isNotBlank()) {
            try {
                val f = File(song.path.substringBeforeLast('.') + ".lrc")
                if (f.isFile && f.canRead()) {
                    LyricsStore.parse(f.readText())?.let { return it }
                }
            } catch (_: Throwable) {
            }
        }
        // 2) pasta escolhida: pelo nome do arquivo, depois pelo título
        val uri = index[baseName(song.fileName)] ?: index[song.title.trim().lowercase()]
        if (uri != null) {
            try {
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                if (text != null) LyricsStore.parse(text)?.let { return it }
            } catch (_: Throwable) {
            }
        }
        return null
    }
}
