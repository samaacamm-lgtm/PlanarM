package com.example.planarm

import android.app.Application
import com.example.planarm.data.cloud.CloudSyncManager
import dagger.hilt.android.HiltAndroidApp
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.downloader.Downloader
import javax.inject.Inject

@HiltAndroidApp
class PlanarMApplication : Application() {

    @Inject
    lateinit var downloader: Downloader

    @Inject
    lateinit var cloudSync: CloudSyncManager

    override fun onCreate() {
        super.onCreate()
        CrashReporter.install(this)
        NewPipe.init(downloader)
        // Mulai mendengarkan status masuk: sinkron ke Firestore jalan selama ada akun
        cloudSync.start()
    }
}
