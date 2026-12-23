package app.recyclens.shared.di

import app.cash.sqldelight.driver.native.NativeSqliteDriver
import app.recyclens.shared.data.capture.IosCameraSession
import app.recyclens.shared.data.capture.IosGalleryPicker
import app.recyclens.shared.data.db.DatabaseDriverFactory
import app.recyclens.shared.data.image.IosImageProcessor
import app.recyclens.shared.data.location.IosLocationProvider
import app.recyclens.shared.data.permission.IosPermissionController
import app.recyclens.shared.db.RecyclensDatabase
import app.recyclens.shared.domain.capture.CameraSessionFactory
import app.recyclens.shared.domain.capture.GalleryPicker
import app.recyclens.shared.domain.capture.ImageProcessor
import app.recyclens.shared.domain.capture.LocationProvider
import app.recyclens.shared.domain.permission.PermissionController
import org.koin.core.module.Module
import org.koin.dsl.module

actual fun platformModule(): Module =
    module {
        single<DatabaseDriverFactory> {
            DatabaseDriverFactory {
                NativeSqliteDriver(RecyclensDatabase.Schema, "recyclens.db")
            }
        }
        single<PermissionController> { IosPermissionController() }
        single<LocationProvider> { IosLocationProvider(get()) }
        single<GalleryPicker> { IosGalleryPicker() }
        single<ImageProcessor> { IosImageProcessor() }
        factory<CameraSessionFactory> {
            CameraSessionFactory { IosCameraSession() }
        }
    }
