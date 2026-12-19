package com.example.planarm.player

import androidx.media3.common.C
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy

/**
 * Bawaan ExoPlayer mencoba ulang tiap kegagalan pemuatan sampai 3 kali, dan tiap percobaan
 * memanggil NewPipe lagi (beberapa detik). Untuk lagu yang memang tidak tersedia itu hanya
 * membuat pengguna menunggu dalam diam, jadi untuk kasus itu tidak ada percobaan ulang.
 */
class PlanarLoadErrorHandlingPolicy : DefaultLoadErrorHandlingPolicy() {
    override fun getRetryDelayMsFor(loadErrorInfo: LoadErrorHandlingPolicy.LoadErrorInfo): Long {
        val error = loadErrorInfo.exception
        // Lagu tak tersedia: percobaan ulang cuma membuat diam. YouTube menahan akses: percobaan
        // ulang beruntun justru menambah permintaan ke IP yang sedang ditahan; pemutar yang
        // mengatur percobaan ulang dengan jeda lebih panjang.
        if (error.findCause<UnplayableSongException>() != null ||
            error.findCause<YoutubeBlockedException>() != null
        ) {
            return C.TIME_UNSET
        }
        return super.getRetryDelayMsFor(loadErrorInfo)
    }
}
