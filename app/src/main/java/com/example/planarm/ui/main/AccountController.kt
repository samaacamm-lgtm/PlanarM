package com.example.planarm.ui.main

import android.app.Activity
import android.net.Uri
import com.example.planarm.data.auth.GoogleAccountInfo
import com.example.planarm.data.auth.GoogleAuthManager
import com.example.planarm.data.preferences.AccountProfile
import com.example.planarm.data.preferences.AppPreferences
import com.example.planarm.data.preferences.AppSettings
import com.example.planarm.data.preferences.AudioQuality
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** Akun Google, profil, dan pengaturan aplikasi (kualitas audio, efek kaca). */
class AccountController(
    private val preferences: AppPreferences,
    private val auth: GoogleAuthManager,
    private val scope: CoroutineScope
) {
    val profile: StateFlow<AccountProfile?> = preferences.profile
    val settings: StateFlow<AppSettings> = preferences.settings

    val isGoogleConfigured: Boolean
        get() = auth.isConfigured

    fun signIn(activity: Activity, onResult: (Result<GoogleAccountInfo>) -> Unit) {
        scope.launch {
            val result = auth.signIn(activity)
            result.onSuccess { preferences.signIn(it.name, it.email, it.photoUrl) }
            onResult(result)
        }
    }

    fun signOut() {
        scope.launch {
            auth.signOut()
            preferences.signOut()
        }
    }

    fun setDisplayName(name: String) = preferences.setCustomName(name)

    fun setPhoto(source: Uri, onResult: (Boolean) -> Unit) {
        scope.launch { onResult(preferences.setCustomPhoto(source)) }
    }

    fun setAudioQuality(quality: AudioQuality) = preferences.setAudioQuality(quality)

    fun setGlassEffect(enabled: Boolean) = preferences.setGlassEffect(enabled)
}
