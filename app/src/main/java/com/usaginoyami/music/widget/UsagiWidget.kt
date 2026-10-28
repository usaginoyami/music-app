package com.usaginoyami.music.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.widget.RemoteViews
import androidx.media3.common.Player
import com.usaginoyami.music.MainActivity
import com.usaginoyami.music.R
import com.usaginoyami.music.player.PlayerHolder

/** Widget da tela inicial: capa, título, artista e controles (anterior, tocar/pausar, próxima). */
class UsagiWidget : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        appWidgetManager.updateAppWidget(appWidgetIds, WidgetUpdater.build(context))
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val player = PlayerHolder.player ?: return
        when (intent.action) {
            ACTION_PLAY_PAUSE -> if (player.isPlaying) player.pause() else player.play()
            ACTION_NEXT -> player.seekToNextMediaItem()
            ACTION_PREV ->
                if (player.currentPosition > 3000) player.seekTo(0) else player.seekToPreviousMediaItem()
        }
    }

    companion object {
        const val ACTION_PLAY_PAUSE = "com.usaginoyami.music.widget.PLAY_PAUSE"
        const val ACTION_NEXT = "com.usaginoyami.music.widget.NEXT"
        const val ACTION_PREV = "com.usaginoyami.music.widget.PREV"
    }
}

object WidgetUpdater {

    /** Atualiza todos os widgets colocados na tela inicial (se houver). */
    fun update(context: Context) {
        val app = context.applicationContext
        val manager = AppWidgetManager.getInstance(app)
        val ids = manager.getAppWidgetIds(ComponentName(app, UsagiWidget::class.java))
        if (ids.isEmpty()) return
        manager.updateAppWidget(ids, build(app))
    }

    fun build(context: Context): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_player)
        val player = PlayerHolder.player
        val hasItem = player != null && player.currentMediaItem != null
        val meta = player?.mediaMetadata

        views.setTextViewText(
            R.id.widget_title,
            if (hasItem) (meta?.title ?: "—") else "Usagi Music"
        )
        views.setTextViewText(
            R.id.widget_artist,
            if (hasItem) (meta?.artist ?: "") else "Toque para abrir"
        )
        views.setImageViewBitmap(R.id.widget_cover, cover(context, if (hasItem) meta?.artworkData else null))

        val playing = player != null && hasItem && player.playWhenReady &&
            player.playbackState != Player.STATE_IDLE &&
            player.playbackState != Player.STATE_ENDED
        views.setImageViewResource(R.id.widget_play, if (playing) R.drawable.ic_w_pause else R.drawable.ic_w_play)

        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        views.setOnClickPendingIntent(R.id.widget_root, open)
        views.setOnClickPendingIntent(R.id.widget_cover, open)

        if (player != null) {
            // app/serviço ativo: os botões controlam o player direto
            views.setOnClickPendingIntent(R.id.widget_prev, broadcast(context, UsagiWidget.ACTION_PREV, 1))
            views.setOnClickPendingIntent(R.id.widget_play, broadcast(context, UsagiWidget.ACTION_PLAY_PAUSE, 2))
            views.setOnClickPendingIntent(R.id.widget_next, broadcast(context, UsagiWidget.ACTION_NEXT, 3))
        } else {
            // serviço parado: os botões abrem o app (que recarrega a última fila)
            views.setOnClickPendingIntent(R.id.widget_prev, open)
            views.setOnClickPendingIntent(R.id.widget_play, open)
            views.setOnClickPendingIntent(R.id.widget_next, open)
        }
        return views
    }

    private fun broadcast(context: Context, action: String, requestCode: Int): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            requestCode,
            Intent(context, UsagiWidget::class.java).setAction(action),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

    private fun cover(context: Context, artwork: ByteArray?): Bitmap {
        val decoded = artwork?.let {
            BitmapFactory.decodeByteArray(it, 0, it.size, BitmapFactory.Options().apply { inSampleSize = 2 })
        } ?: BitmapFactory.decodeResource(context.resources, R.drawable.bunny_cover)
        val scaled = Bitmap.createScaledBitmap(decoded, 192, 192, true)
        return rounded(scaled, 28f)
    }

    private fun rounded(src: Bitmap, radius: Float): Bitmap {
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = BitmapShader(src, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        }
        Canvas(out).drawRoundRect(
            RectF(0f, 0f, src.width.toFloat(), src.height.toFloat()),
            radius, radius, paint
        )
        return out
    }
}
