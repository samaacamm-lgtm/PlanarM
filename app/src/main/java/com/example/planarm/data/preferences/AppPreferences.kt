package com.example.planarm.data.preferences

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File

data class AppSettings(
    val audioQuality: AudioQuality = AudioQuality.HIGH,
    val glassEffect: Boolean = true
)

/** Akun yang sedang masuk. Nama dan foto bisa diganti pengguna tanpa mengubah akun Google-nya. */
data class AccountProfile(
    val googleName: String,
    val email: String,
    val googlePhotoUrl: String?,
    val customName: String? = null,
    val customPhotoPath: String? = null
) {
    val displayName: String
        get() = customName?.takeIf { it.isNotBlank() } ?: googleName

    /** Model untuk Coil: file foto buatan pengguna kalau ada, selain itu foto akun Google. */
    val photoModel: Any?
        get() = customPhotoPath?.let { File(it) }?.takeIf { it.exists() } ?: googlePhotoUrl
}

/** Pengaturan aplikasi dan profil akun, disimpan di SharedPreferences. */
class AppPreferences(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(readSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private val _profile = MutableStateFlow(readProfile())
    val profile: StateFlow<AccountProfile?> = _profile.asStateFlow()

    /** UID akun cloud yang terakhir disinkronkan di perangkat ini (untuk mendeteksi pergantian akun). */
    var lastSyncedUid: String?
        get() = prefs.getString(KEY_LAST_SYNCED_UID, null)
        set(value) {
            prefs.edit().putString(KEY_LAST_SYNCED_UID, value).apply()
        }

    fun setAudioQuality(quality: AudioQuality) {
        prefs.edit().putString(KEY_AUDIO_QUALITY, quality.name).apply()
        _settings.value = _settings.value.copy(audioQuality = quality)
    }

    fun setGlassEffect(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_GLASS_EFFECT, enabled).apply()
        _settings.value = _settings.value.copy(glassEffect = enabled)
    }

    fun signIn(googleName: String, email: String, photoUrl: String?) {
        // Masuk lagi dengan akun yang sama mempertahankan nama/foto buatan pengguna
        val previous = _profile.value?.takeIf { it.email == email }
        val profile = AccountProfile(
            googleName = googleName,
            email = email,
            googlePhotoUrl = photoUrl,
            customName = previous?.customName,
            customPhotoPath = previous?.customPhotoPath
        )
        saveProfile(profile)
    }

    fun signOut() {
        _profile.value?.customPhotoPath?.let { File(it).delete() }
        prefs.edit()
            .remove(KEY_PROFILE_NAME)
            .remove(KEY_PROFILE_EMAIL)
            .remove(KEY_PROFILE_PHOTO_URL)
            .remove(KEY_PROFILE_CUSTOM_NAME)
            .remove(KEY_PROFILE_CUSTOM_PHOTO)
            .apply()
        _profile.value = null
    }

    fun setCustomName(name: String) {
        val current = _profile.value ?: return
        saveProfile(current.copy(customName = name.trim().takeIf { it.isNotEmpty() }))
    }

    /** Menyalin foto pilihan pengguna ke penyimpanan aplikasi (tidak bergantung pada URI sumber). */
    suspend fun setCustomPhoto(source: Uri): Boolean {
        val current = _profile.value ?: return false
        val saved = withContext(Dispatchers.IO) {
            try {
                // Nama baru tiap kali supaya cache gambar tidak menampilkan foto lama
                val target = File(appContext.filesDir, "profile_photo_${System.currentTimeMillis()}.jpg")
                appContext.contentResolver.openInputStream(source)?.use { input ->
                    target.outputStream().use { output -> input.copyTo(output) }
                } ?: return@withContext null
                target.takeIf { it.length() > 0L }
            } catch (e: Exception) {
                null
            }
        } ?: return false

        current.customPhotoPath?.let { File(it).delete() }
        saveProfile(current.copy(customPhotoPath = saved.absolutePath))
        return true
    }

    private fun saveProfile(profile: AccountProfile) {
        prefs.edit()
            .putString(KEY_PROFILE_NAME, profile.googleName)
            .putString(KEY_PROFILE_EMAIL, profile.email)
            .putString(KEY_PROFILE_PHOTO_URL, profile.googlePhotoUrl)
            .putString(KEY_PROFILE_CUSTOM_NAME, profile.customName)
            .putString(KEY_PROFILE_CUSTOM_PHOTO, profile.customPhotoPath)
            .apply()
        _profile.value = profile
    }

    private fun readSettings(): AppSettings {
        val quality = prefs.getString(KEY_AUDIO_QUALITY, null)
            ?.let { name -> AudioQuality.entries.firstOrNull { it.name == name } }
            ?: AudioQuality.HIGH
        return AppSettings(
            audioQuality = quality,
            glassEffect = prefs.getBoolean(KEY_GLASS_EFFECT, true)
        )
    }

    private fun readProfile(): AccountProfile? {
        val email = prefs.getString(KEY_PROFILE_EMAIL, null) ?: return null
        return AccountProfile(
            googleName = prefs.getString(KEY_PROFILE_NAME, null) ?: email,
            email = email,
            googlePhotoUrl = prefs.getString(KEY_PROFILE_PHOTO_URL, null),
            customName = prefs.getString(KEY_PROFILE_CUSTOM_NAME, null),
            customPhotoPath = prefs.getString(KEY_PROFILE_CUSTOM_PHOTO, null)
        )
    }

    private companion object {
        const val FILE_NAME = "planarm_prefs"
        const val KEY_AUDIO_QUALITY = "audio_quality"
        const val KEY_GLASS_EFFECT = "glass_effect"
        const val KEY_LAST_SYNCED_UID = "last_synced_uid"
        const val KEY_PROFILE_NAME = "profile_name"
        const val KEY_PROFILE_EMAIL = "profile_email"
        const val KEY_PROFILE_PHOTO_URL = "profile_photo_url"
        const val KEY_PROFILE_CUSTOM_NAME = "profile_custom_name"
        const val KEY_PROFILE_CUSTOM_PHOTO = "profile_custom_photo"
    }
}
