package com.example.planarm.data.cloud

enum class ChangeType { ADDED, MODIFIED, REMOVED }

/** Satu perubahan dokumen di cloud (bentuk netral, tidak bergantung pada Firebase). */
class RemoteChange(
    val key: String,
    val type: ChangeType,
    val data: Map<String, Any?>?
)

/**
 * Inti sinkronisasi dua arah antara data lokal (Room) dan koleksi di cloud, per kunci dokumen.
 * Murni Kotlin: tidak bergantung pada Firebase/Android, tidak thread-safe (pemanggil harus
 * menjalankannya satu per satu), dan diuji di SyncEngineTest.
 *
 * Aturan:
 *  - [known] mengingat sidik jari terakhir yang diketahui sama dengan isi cloud. Perubahan
 *    cloud yang sidik jarinya sama dengan [known] adalah pantulan tulisan kita sendiri dan
 *    diabaikan; begitu pula perubahan lokal yang baru kita terapkan dari cloud tidak dikirim balik.
 *  - Data hanya ada di cloud -> disalin ke lokal. Hanya ada di lokal -> dikirim ke cloud.
 *  - Ada di keduanya tapi beda -> pemenang ditentukan [remoteWins] (harus urutan total yang
 *    sama di semua perangkat, supaya dua perangkat tidak saling menimpa tanpa akhir).
 *  - Dokumen dihapus di cloud -> dihapus di lokal; dihapus di lokal -> dihapus di cloud.
 */
class SyncEngine<T : Any>(
    private val keyOf: (T) -> String,
    private val fingerprint: (T) -> String,
    private val toData: (T) -> Map<String, Any?>,
    private val fromData: (String, Map<String, Any?>) -> T?,
    private val remoteWins: (remote: T, local: T) -> Boolean,
    private val applyRemote: suspend (T) -> Unit,
    /** null = penghapusan di cloud diabaikan (mis. riwayat yang hanya jendela terbaru). */
    private val removeLocal: (suspend (String) -> Unit)?,
    private val writeRemote: (String, Map<String, Any?>) -> Unit,
    private val deleteRemote: (String) -> Unit,
    /** Dipanggil kalau memproses satu item gagal; item lain tetap diproses. */
    private val onItemError: (key: String, error: Throwable) -> Unit = { _, _ -> }
) {
    private val known = HashMap<String, String>()

    /** Menerapkan perubahan dari cloud ke data lokal ([local] = isi lokal saat ini). */
    suspend fun onRemoteChanges(changes: List<RemoteChange>, local: List<T>) {
        val localByKey = local.associateBy(keyOf).toMutableMap()

        for (change in changes) {
            val key = change.key
            try {
                applyChange(change, localByKey)
            } catch (e: java.util.concurrent.CancellationException) {
                throw e
            } catch (e: Exception) {
                onItemError(key, e)
            }
        }
    }

    private suspend fun applyChange(change: RemoteChange, localByKey: MutableMap<String, T>) {
        val key = change.key
        if (change.type == ChangeType.REMOVED) {
            if (removeLocal != null && known.remove(key) != null) {
                removeLocal.invoke(key)
                localByKey.remove(key)
            }
            return
        }

        val remote = change.data?.let { fromData(key, it) } ?: return
        val remoteFingerprint = fingerprint(remote)
        if (known[key] == remoteFingerprint) return // pantulan tulisan sendiri

        val mine = localByKey[key]
        when {
            mine == null -> {
                known[key] = remoteFingerprint
                applyRemote(remote)
                localByKey[key] = remote
            }

            fingerprint(mine) == remoteFingerprint -> known[key] = remoteFingerprint

            remoteWins(remote, mine) -> {
                known[key] = remoteFingerprint
                applyRemote(remote)
                localByKey[key] = remote
            }

            // Versi lokal menang: pushLocal() mengirimnya ke cloud.
        }
    }

    /** Mengirim perubahan lokal (tambah / ubah / hapus) ke cloud. */
    fun pushLocal(local: List<T>) {
        val byKey = local.associateBy(keyOf)

        for ((key, item) in byKey) {
            try {
                val current = fingerprint(item)
                if (known[key] != current) {
                    // known diisi dulu: item yang gagal terkirim tidak dicoba ulang terus-menerus
                    known[key] = current
                    writeRemote(key, toData(item))
                }
            } catch (e: Exception) {
                onItemError(key, e)
            }
        }
        for (key in known.keys.toList()) {
            if (key !in byKey) {
                known.remove(key)
                try {
                    deleteRemote(key)
                } catch (e: Exception) {
                    onItemError(key, e)
                }
            }
        }
    }
}
