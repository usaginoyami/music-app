package com.usaginoyami.music.player

import android.content.Context
import android.os.SystemClock
import androidx.media3.common.C
import androidx.media3.common.Player
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

/**
 * Ponte entre o serviço (dono do ExoPlayer) e a UI: o equalizador e o visualizador
 * precisam do audioSessionId do player.
 */
object PlayerHolder {
    val audioSessionId = MutableStateFlow(0)

    /** O player do serviço, enquanto o serviço estiver vivo (usado pelo widget). */
    @Volatile
    var player: Player? = null
}

/** Ajustes de reprodução que valem para o serviço e para a tela. */
object PlaybackSettings {
    /** Fade entre faixas, em segundos (0 = desligado). */
    val fadeSeconds = MutableStateFlow(0)

    fun load(context: Context) {
        fadeSeconds.value = context.getSharedPreferences("playback", Context.MODE_PRIVATE).getInt("fade", 0)
    }

    fun setFade(context: Context, seconds: Int) {
        context.getSharedPreferences("playback", Context.MODE_PRIVATE).edit().putInt("fade", seconds).apply()
        fadeSeconds.value = seconds
    }
}

/**
 * Timer de sono. Vive no processo do serviço (não na tela), então continua valendo
 * mesmo se você fechar o app deslizando.
 */
object SleepTimer {
    val remainingMs = MutableStateFlow<Long?>(null)
    val atEndOfTrack = MutableStateFlow(false)

    /** Definido pelo PlaybackService. */
    @Volatile
    var player: Player? = null

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var job: Job? = null

    fun startMinutes(minutes: Int) {
        cancel()
        val end = SystemClock.elapsedRealtime() + minutes * 60_000L
        job = scope.launch {
            while (true) {
                val left = end - SystemClock.elapsedRealtime()
                if (left <= 0) {
                    player?.pause()
                    remainingMs.value = null
                    break
                }
                remainingMs.value = (left + 999) / 1000 * 1000
                delay(500)
            }
        }
    }

    fun startEndOfTrack() {
        cancel()
        atEndOfTrack.value = true
        job = scope.launch {
            while (true) {
                val p = player
                if (p != null && p.isPlaying && p.duration != C.TIME_UNSET &&
                    p.currentPosition >= p.duration - 600
                ) {
                    p.pause()
                    atEndOfTrack.value = false
                    break
                }
                delay(250)
            }
        }
    }

    fun cancel() {
        job?.cancel()
        job = null
        remainingMs.value = null
        atEndOfTrack.value = false
    }
}
