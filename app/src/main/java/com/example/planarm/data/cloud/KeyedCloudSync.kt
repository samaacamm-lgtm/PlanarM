package com.example.planarm.data.cloud

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Menyambungkan [SyncEngine] ke koleksi cloud dan ke perubahan data lokal.
 *  - Perubahan dari cloud (termasuk snapshot awal) diterapkan ke lokal.
 *  - Setiap data lokal berubah ([trigger] emit), isi lokal dibaca ulang dan perubahannya dikirim.
 * Semua operasi diserialkan dengan mutex, dan isi lokal selalu dibaca ulang di dalam kunci
 * supaya keadaan setengah jadi (mis. daftar putar yang sedang ditulis ulang) tidak pernah terkirim.
 */
class KeyedCloudSync<T : Any>(
    private val remote: RemoteStore,
    private val trigger: Flow<*>,
    private val readLocal: suspend () -> List<T>,
    keyOf: (T) -> String,
    fingerprint: (T) -> String,
    toData: (T) -> Map<String, Any?>,
    fromData: (String, Map<String, Any?>) -> T?,
    remoteWins: (remote: T, local: T) -> Boolean,
    applyRemote: suspend (T) -> Unit,
    removeLocal: (suspend (String) -> Unit)?
) {
    private val mutex = Mutex()
    private var stopListening: (() -> Unit)? = null
    private var observer: Job? = null
    private var onErrorHandler: (Throwable) -> Unit = {}

    private val engine = SyncEngine(
        keyOf = keyOf,
        fingerprint = fingerprint,
        toData = toData,
        fromData = fromData,
        remoteWins = remoteWins,
        applyRemote = applyRemote,
        removeLocal = removeLocal,
        writeRemote = { key, data -> remote.set(key, data) { onErrorHandler(it) } },
        deleteRemote = { key -> remote.delete(key) { onErrorHandler(it) } },
        onItemError = { _, error -> onErrorHandler(error) }
    )

    fun start(scope: CoroutineScope, onSynced: () -> Unit, onError: (Throwable) -> Unit) {
        onErrorHandler = onError
        var observing = false

        stopListening = remote.listen(
            onChanges = { changes ->
                scope.launch {
                    try {
                        mutex.withLock {
                            engine.onRemoteChanges(changes, readLocal())
                            // Kalau versi lokal yang menang / data lokal baru, kirim ke cloud
                            engine.pushLocal(readLocal())
                            if (!observing) {
                                observing = true
                                observer = scope.launch {
                                    try {
                                        trigger.conflate().collect {
                                            mutex.withLock {
                                                try {
                                                    engine.pushLocal(readLocal())
                                                } catch (e: CancellationException) {
                                                    throw e
                                                } catch (e: Exception) {
                                                    onErrorHandler(e)
                                                }
                                            }
                                        }
                                    } catch (e: CancellationException) {
                                        throw e
                                    } catch (e: Exception) {
                                        onErrorHandler(e)
                                    }
                                }
                            }
                        }
                        onSynced()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        // Sinkron tidak boleh menjatuhkan aplikasi: laporkan saja
                        onErrorHandler(e)
                    }
                }
            },
            onError = onError
        )
    }

    fun stop() {
        stopListening?.invoke()
        stopListening = null
        observer?.cancel()
        observer = null
    }
}
