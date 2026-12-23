package app.recyclens.shared.di

import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import app.recyclens.shared.data.capture.AndroidCameraSession
import app.recyclens.shared.data.capture.AndroidGalleryPicker
import app.recyclens.shared.data.db.DatabaseDriverFactory
import app.recyclens.shared.data.image.AndroidImageProcessor
import app.recyclens.shared.data.location.AndroidLocationProvider
import app.recyclens.shared.data.permission.AndroidPermissionController
import app.recyclens.shared.db.RecyclensDatabase
import app.recyclens.shared.domain.capture.CameraSessionFactory
import app.recyclens.shared.domain.capture.GalleryPicker
import app.recyclens.shared.domain.capture.ImageProcessor
import app.recyclens.shared.domain.capture.LocationProvider
import app.recyclens.shared.domain.permission.PermissionController
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.Module
import org.koin.dsl.module

actual fun platformModule(): Module =
    module {
        single<DatabaseDriverFactory> {
            DatabaseDriverFactory {
                AndroidSqliteDriver(RecyclensDatabase.Schema, androidContext(), "recyclens.db")
            }
        }
        single<PermissionController> { AndroidPermissionController() }
        single<LocationProvider> { AndroidLocationProvider(androidContext(), get()) }
        single<GalleryPicker> { AndroidGalleryPicker() }
        single<ImageProcessor> { AndroidImageProcessor() }
        factory<CameraSessionFactory> {
            CameraSessionFactory { AndroidCameraSession(androidContext()) }
        }
    }
