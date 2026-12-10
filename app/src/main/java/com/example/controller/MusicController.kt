package com.example.controller

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.provider.MediaStore

data class LocalSong(val id: Long, val title: String, val artist: String, val uri: Uri)

class MusicController(private val context: Context) {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var mediaPlayer: MediaPlayer? = null
    private var songList = listOf<LocalSong>()
    private var currentSongIndex = 0

    fun scanLocalSongs(): List<LocalSong> {
        val list = mutableListOf<LocalSong>()
        try {
            val cursor = context.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                arrayOf(
                    MediaStore.Audio.Media._ID,
                    MediaStore.Audio.Media.TITLE,
                    MediaStore.Audio.Media.ARTIST
                ),
                "${MediaStore.Audio.Media.IS_MUSIC} != 0",
                null,
                "${MediaStore.Audio.Media.TITLE} ASC"
            )

            cursor?.use {
                val idCol = it.getColumnIndex(MediaStore.Audio.Media._ID)
                val titleCol = it.getColumnIndex(MediaStore.Audio.Media.TITLE)
                val artistCol = it.getColumnIndex(MediaStore.Audio.Media.ARTIST)

                while (it.moveToNext()) {
                    val id = if (idCol >= 0) it.getLong(idCol) else 0L
                    val title = if (titleCol >= 0) it.getString(titleCol) else "Track $id"
                    val artist = if (artistCol >= 0) it.getString(artistCol) else "Unknown Artist"
                    val contentUri = Uri.withAppendedPath(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id.toString())
                    list.add(LocalSong(id, title, artist, contentUri))
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        songList = list
        return list
    }

    fun playMusic(): String {
        if (songList.isEmpty()) {
            scanLocalSongs()
        }

        if (songList.isNotEmpty()) {
            val song = songList[currentSongIndex]
            try {
                mediaPlayer?.release()
                mediaPlayer = MediaPlayer.create(context, song.uri)?.apply {
                    start()
                }
                return "Playing ${song.title} by ${song.artist}"
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        // Fallback: Launch default media player intent
        try {
            val intent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_APP_MUSIC)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
            return "Opened default music app"
        } catch (e: Exception) {
            return "No local music tracks found"
        }
    }

    fun pauseMusic(): String {
        return if (mediaPlayer?.isPlaying == true) {
            mediaPlayer?.pause()
            "Music paused"
        } else {
            "Music is already paused"
        }
    }

    fun resumeMusic(): String {
        return if (mediaPlayer != null && !mediaPlayer!!.isPlaying) {
            mediaPlayer?.start()
            "Music resumed"
        } else {
            playMusic()
        }
    }

    fun nextSong(): String {
        if (songList.isNotEmpty()) {
            currentSongIndex = (currentSongIndex + 1) % songList.size
            return playMusic()
        }
        return "No next track available"
    }

    fun previousSong(): String {
        if (songList.isNotEmpty()) {
            currentSongIndex = if (currentSongIndex - 1 < 0) songList.size - 1 else currentSongIndex - 1
            return playMusic()
        }
        return "No previous track available"
    }

    fun volumeUp(): String {
        audioManager.adjustStreamVolume(
            AudioManager.STREAM_MUSIC,
            AudioManager.ADJUST_RAISE,
            AudioManager.FLAG_SHOW_UI
        )
        val current = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val pct = if (max > 0) (current * 100) / max else 0
        return "Volume increased to $pct percent"
    }

    fun volumeDown(): String {
        audioManager.adjustStreamVolume(
            AudioManager.STREAM_MUSIC,
            AudioManager.ADJUST_LOWER,
            AudioManager.FLAG_SHOW_UI
        )
        val current = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val pct = if (max > 0) (current * 100) / max else 0
        return "Volume decreased to $pct percent"
    }

    fun openSpotify(): Boolean {
        return try {
            val intent = context.packageManager.getLaunchIntentForPackage("com.spotify.music")
            if (intent != null) {
                intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
                context.startActivity(intent)
                true
            } else false
        } catch (e: Exception) {
            false
        }
    }

    fun openYouTubeMusic(): Boolean {
        return try {
            val intent = context.packageManager.getLaunchIntentForPackage("com.google.android.apps.youtube.music")
            if (intent != null) {
                intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
                context.startActivity(intent)
                true
            } else false
        } catch (e: Exception) {
            false
        }
    }

    fun release() {
        try {
            mediaPlayer?.release()
        } catch (e: Exception) {
            e.printStackTrace()
        } finally {
            mediaPlayer = null
        }
    }
}
