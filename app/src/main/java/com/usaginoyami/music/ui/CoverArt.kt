package com.usaginoyami.music.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.LruCache
import android.util.Size
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.usaginoyami.music.R
import com.usaginoyami.music.data.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object CoverLoader {

    private val cache = object : LruCache<String, Bitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }
    private val missing = HashSet<String>()

    suspend fun load(context: Context, song: Song, big: Boolean): Bitmap? =
        loadPx(context, song.id, song.uri, if (big) 720 else 160)

    /** Carrega a capa (miniatura do sistema ou imagem embutida no arquivo). Null se não tiver. */
    suspend fun loadPx(context: Context, id: Long, uri: Uri, px: Int): Bitmap? =
        withContext(Dispatchers.IO) {
            val key = "$id:$px"
            cache.get(key)?.let { return@withContext it }
            if (synchronized(missing) { key in missing }) return@withContext null

            var bmp: Bitmap? = null
            if (Build.VERSION.SDK_INT >= 29) {
                bmp = runCatching {
                    context.contentResolver.loadThumbnail(uri, Size(px, px), null)
                }.getOrNull()
            }
            if (bmp == null) bmp = embeddedPicture(context, uri, px)

            if (bmp != null) cache.put(key, bmp) else synchronized(missing) { missing.add(key) }
            bmp
        }

    private fun embeddedPicture(context: Context, uri: Uri, px: Int): Bitmap? {
        val r = MediaMetadataRetriever()
        return try {
            r.setDataSource(context, uri)
            val data = r.embeddedPicture ?: return null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(data, 0, data.size, bounds)
            val sample = (minOf(bounds.outWidth, bounds.outHeight) / px).coerceAtLeast(1)
            BitmapFactory.decodeByteArray(
                data, 0, data.size,
                BitmapFactory.Options().apply { inSampleSize = sample }
            )
        } catch (t: Throwable) {
            null
        } finally {
            try {
                r.release()
            } catch (_: Throwable) {
            }
        }
    }
}

/** Mostra a capa da música; sem capa, mostra o coelho do Usagi. */
@Composable
fun CoverArt(song: Song?, modifier: Modifier = Modifier, big: Boolean = false) {
    val context = LocalContext.current
    val bitmap by produceState<Bitmap?>(null, song?.id, big) {
        value = if (song == null) null else CoverLoader.load(context, song, big)
    }
    Box(
        modifier
            .clip(RoundedCornerShape(if (big) 20.dp else 10.dp))
            .background(UsagiColors.Surface2),
        contentAlignment = Alignment.Center
    ) {
        val b = bitmap
        if (b != null) {
            Image(
                bitmap = b.asImageBitmap(),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            Image(
                painter = painterResource(R.drawable.bunny_cover),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        }
    }
}
