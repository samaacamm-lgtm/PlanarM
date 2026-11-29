package com.example.planarm

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.downloader.Downloader
import javax.inject.Inject

@HiltAndroidApp
class PlanarMApplication : Application() {

    @Inject
    lateinit var downloader: Downloader

    override fun onCreate() {
        super.onCreate()
        NewPipe.init(downloader)
    }
}
