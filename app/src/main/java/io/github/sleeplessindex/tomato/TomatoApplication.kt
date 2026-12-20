package io.github.sleeplessindex.tomato

import android.app.Application
import io.github.sleeplessindex.tomato.shizuku.ShizukuAccess

class TomatoApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        ShizukuAccess.init(this)
    }
}
