package app.recyclens.android

import android.app.Application
import app.recyclens.shared.di.initKoin
import org.koin.android.ext.koin.androidContext

class RecyclensApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        initKoin {
            androidContext(this@RecyclensApplication)
        }
    }
}
