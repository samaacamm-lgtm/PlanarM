package com.example.planarm.data.cloud

import java.net.URLDecoder
import java.net.URLEncoder

/**
 * ID lagu bisa berupa apa saja (termasuk URL penuh yang mengandung "/"), padahal nama dokumen
 * Firestore tidak boleh berisi "/", kosong, "." / "..", atau berpola "__xxx__". Fungsi ini
 * mengubah ID menjadi nama dokumen yang sah dan bisa dikembalikan lagi. ID YouTube biasa
 * (huruf, angka, "-", "_") tidak berubah, jadi dokumen yang sudah ada tetap cocok.
 */
object DocKeys {
    private const val MAX_KEY_BYTES = 1000

    /** Nama dokumen untuk [id], atau null kalau tidak bisa dipakai (kosong / terlalu panjang). */
    fun encode(id: String): String? {
        if (id.isBlank()) return null
        var key = URLEncoder.encode(id, "UTF-8")
        if (key == ".") key = "%2E"
        if (key == "..") key = "%2E%2E"
        if (key.startsWith("__") && key.endsWith("__")) key = "%5F" + key.substring(1)
        return key.takeIf { it.toByteArray().size <= MAX_KEY_BYTES }
    }

    fun decode(key: String): String = URLDecoder.decode(key, "UTF-8")
}
