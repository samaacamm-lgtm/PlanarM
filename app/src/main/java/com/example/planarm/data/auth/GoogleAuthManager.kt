package com.example.planarm.data.auth

import android.app.Activity
import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.planarm.BuildConfig
import com.example.planarm.R
import com.example.planarm.data.cloud.await
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.CancellationException

data class GoogleAccountInfo(
    val name: String,
    val email: String,
    val photoUrl: String?,
    /** Terisi kalau masuk Google berhasil tetapi sambungan ke Firebase (sinkron cloud) gagal. */
    val cloudError: String? = null
)

/** Gagal masuk dengan pesan yang siap ditampilkan; [cancelled] true kalau pengguna membatalkan. */
class SignInException(
    val userMessage: String,
    val cancelled: Boolean = false,
    cause: Throwable? = null
) : Exception(userMessage, cause)

/**
 * Masuk dengan Google lewat Credential Manager. Web client ID diambil dari google-services.json
 * (plugin Google services menjadikannya string `default_web_client_id`); GOOGLE_WEB_CLIENT_ID di
 * build bisa dipakai untuk menimpanya. Klien OAuth Android (package + SHA-1 aplikasi) harus sudah
 * terdaftar di proyek Firebase / Google Cloud yang sama.
 */
class GoogleAuthManager(private val context: Context) {

    private val serverClientId: String
        get() = BuildConfig.GOOGLE_WEB_CLIENT_ID.ifBlank {
            context.getString(R.string.default_web_client_id)
        }

    val isConfigured: Boolean
        get() = serverClientId.isNotBlank()

    suspend fun signIn(activity: Activity): Result<GoogleAccountInfo> {
        if (!isConfigured) {
            return Result.failure(
                SignInException(
                    "Masuk dengan Google belum dikonfigurasi di versi ini (Web client ID tidak ditemukan)."
                )
            )
        }
        return try {
            val option = GetSignInWithGoogleOption.Builder(serverClientId).build()
            val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
            val response = CredentialManager.create(activity).getCredential(activity, request)

            val credential = response.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val google = GoogleIdTokenCredential.createFrom(credential.data)

                // Hubungkan akun Google ke Firebase Auth: UID-nya dipakai untuk sinkron ke Firestore
                val cloudError = try {
                    FirebaseAuth.getInstance()
                        .signInWithCredential(GoogleAuthProvider.getCredential(google.idToken, null))
                        .await()
                    null
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    "Masuk berhasil, tetapi sinkron cloud belum aktif: ${e.message}. " +
                        "Pastikan Google diaktifkan di Firebase → Authentication → Sign-in method."
                }

                Result.success(
                    GoogleAccountInfo(
                        name = google.displayName
                            ?: google.givenName
                            ?: google.id.substringBefore('@'),
                        email = google.id,
                        photoUrl = google.profilePictureUri?.toString(),
                        cloudError = cloudError
                    )
                )
            } else {
                Result.failure(SignInException("Jenis kredensial tidak dikenali."))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: GetCredentialCancellationException) {
            Result.failure(SignInException("Masuk dibatalkan.", cancelled = true, cause = e))
        } catch (e: NoCredentialException) {
            Result.failure(
                SignInException(
                    "Tidak ada akun Google di perangkat ini. Tambahkan akun Google di Pengaturan lalu coba lagi.",
                    cause = e
                )
            )
        } catch (e: GetCredentialException) {
            Result.failure(
                SignInException(
                    "Gagal masuk dengan Google (${e.type.substringAfterLast('.')}). " +
                        "Pastikan SHA-1 aplikasi sudah didaftarkan di Google Cloud Console.",
                    cause = e
                )
            )
        } catch (e: GoogleIdTokenParsingException) {
            Result.failure(SignInException("Respons Google tidak valid.", cause = e))
        } catch (e: Exception) {
            Result.failure(SignInException("Gagal masuk: ${e.message ?: "kesalahan tidak diketahui"}", cause = e))
        }
    }

    /** Menghapus status kredensial agar pemilih akun Google muncul lagi pada masuk berikutnya. */
    suspend fun signOut() {
        FirebaseAuth.getInstance().signOut()
        try {
            CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Keluar tetap berhasil secara lokal
        }
    }
}
