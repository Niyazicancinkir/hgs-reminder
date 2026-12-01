package com.hgs.kalkan.logic

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.util.Log
import com.hgs.kalkan.R

/**
 * Gişe geçişi anında meme sesini medya kanalından çalar.
 * Telefon sessiz modda olsa bile medya (STREAM_MUSIC) kanalı kısılmadığı için
 * ses duyulur; ek olarak medya sesi çok düşükse %80 seviyesine çekilir.
 */
object SoundPlayer {

    fun playMemeSound(context: Context) {
        try {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            val current = am.getStreamVolume(AudioManager.STREAM_MUSIC)
            if (current < max * 0.6) {
                try {
                    am.setStreamVolume(AudioManager.STREAM_MUSIC, (max * 0.8).toInt(), 0)
                } catch (_: SecurityException) {
                    // Rahatsız Etmeyin modu ses değişikliğini engelleyebilir.
                }
            }

            val player = MediaPlayer()
            player.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            context.resources.openRawResourceFd(R.raw.meme_sound)?.use { afd ->
                player.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
            }
            player.setOnCompletionListener { it.release() }
            player.setOnErrorListener { mp, _, _ -> mp.release(); true }
            player.setOnPreparedListener { it.start() }
            player.prepareAsync()
        } catch (e: Exception) {
            Log.e("SoundPlayer", "Meme sesi çalınamadı", e)
        }
    }
}
