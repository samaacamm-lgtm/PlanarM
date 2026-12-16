package com.example.planarm.data.cloud

import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.EventListener
import com.google.firebase.firestore.Query
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asExecutor

/** Satu koleksi di cloud, dalam bentuk netral supaya [SyncEngine] mudah diuji. */
interface RemoteStore {
    fun set(key: String, data: Map<String, Any?>, onFailure: (Throwable) -> Unit)
    fun delete(key: String, onFailure: (Throwable) -> Unit)

    /** Mulai mendengarkan perubahan; mengembalikan fungsi untuk berhenti. */
    fun listen(onChanges: (List<RemoteChange>) -> Unit, onError: (Throwable) -> Unit): () -> Unit
}

/**
 * Koleksi Firestore. Penulisan langsung masuk ke cache lokal Firestore lalu dikirim ke server
 * saat ada koneksi (aman dipakai offline), jadi tidak ditunggu.
 * [query] boleh lebih sempit daripada koleksinya (mis. 50 riwayat terbaru).
 */
class FirestoreRemoteStore(
    private val collection: CollectionReference,
    private val query: Query = collection
) : RemoteStore {

    // Firestore melempar IllegalArgumentException langsung (bukan lewat Task) untuk nama
    // dokumen / data yang tidak sah, jadi dibungkus dan dilaporkan sebagai kegagalan biasa.
    override fun set(key: String, data: Map<String, Any?>, onFailure: (Throwable) -> Unit) {
        try {
            collection.document(key).set(data).addOnFailureListener { onFailure(it) }
        } catch (e: Exception) {
            onFailure(e)
        }
    }

    override fun delete(key: String, onFailure: (Throwable) -> Unit) {
        try {
            collection.document(key).delete().addOnFailureListener { onFailure(it) }
        } catch (e: Exception) {
            onFailure(e)
        }
    }

    override fun listen(
        onChanges: (List<RemoteChange>) -> Unit,
        onError: (Throwable) -> Unit
    ): () -> Unit {
        val registration = query.addSnapshotListener(
            Dispatchers.IO.asExecutor(),
            EventListener { snapshot, error ->
                try {
                    if (error != null) {
                        onError(error)
                    } else if (snapshot != null) {
                        onChanges(
                            snapshot.documentChanges.map { change ->
                                RemoteChange(
                                    key = change.document.id,
                                    type = when (change.type) {
                                        DocumentChange.Type.ADDED -> ChangeType.ADDED
                                        DocumentChange.Type.MODIFIED -> ChangeType.MODIFIED
                                        DocumentChange.Type.REMOVED -> ChangeType.REMOVED
                                    },
                                    data = change.document.data
                                )
                            }
                        )
                    }
                } catch (e: Exception) {
                    onError(e)
                }
            }
        )
        return { registration.remove() }
    }
}
