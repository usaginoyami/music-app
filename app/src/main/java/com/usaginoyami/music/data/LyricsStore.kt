package com.usaginoyami.music.data

import android.content.Context
import java.io.File

data class LyricLine(val timeMs: Long, val text: String)

/** [synced] = true quando a letra tem marcações de tempo (.lrc). */
class Lyrics(val lines: List<LyricLine>, val synced: Boolean)

/** Guarda as letras importadas pelo usuário na pasta interna do app, uma por música. */
object LyricsStore {

    private val timeTag = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")

    private fun file(context: Context, songId: Long): File =
        File(File(context.filesDir, "lyrics").apply { mkdirs() }, "$songId.txt")

    fun load(context: Context, songId: Long): Lyrics? {
        val f = file(context, songId)
        if (!f.exists()) return null
        return parse(f.readText())
    }

    fun save(context: Context, songId: Long, text: String) {
        file(context, songId).writeText(text)
    }

    fun remove(context: Context, songId: Long) {
        file(context, songId).delete()
    }

    fun parse(raw: String): Lyrics? {
        val timed = ArrayList<LyricLine>()
        val plain = ArrayList<LyricLine>()
        for (line in raw.lineSequence()) {
            val tags = timeTag.findAll(line).toList()
            if (tags.isEmpty()) {
                val t = line.trim()
                // ignora metadados tipo [ar:Artista]
                if (t.isNotEmpty() && !(t.startsWith("[") && t.contains(":") && t.endsWith("]"))) {
                    plain.add(LyricLine(0, t))
                }
                continue
            }
            val text = line.replace(timeTag, "").trim()
            for (m in tags) {
                val min = m.groupValues[1].toLong()
                val sec = m.groupValues[2].toLong()
                val frac = m.groupValues[3]
                val ms = when (frac.length) {
                    0 -> 0L
                    1 -> frac.toLong() * 100
                    2 -> frac.toLong() * 10
                    else -> frac.take(3).toLong()
                }
                timed.add(LyricLine(min * 60_000 + sec * 1000 + ms, text))
            }
        }
        return when {
            timed.isNotEmpty() -> Lyrics(timed.sortedBy { it.timeMs }, synced = true)
            plain.isNotEmpty() -> Lyrics(plain, synced = false)
            else -> null
        }
    }
}
