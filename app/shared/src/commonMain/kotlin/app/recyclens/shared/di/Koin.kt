package app.recyclens.shared.di

import app.cash.sqldelight.db.SqlDriver
import app.recyclens.shared.data.api.AccessTokenProvider
import app.recyclens.shared.data.api.RecyclensApi
import app.recyclens.shared.data.api.createRecyclensHttpClient
import app.recyclens.shared.data.db.DatabaseDriverFactory
import app.recyclens.shared.data.db.createRecyclensDatabase
import app.recyclens.shared.data.processing.ImageProcessingClient
import app.recyclens.shared.domain.capture.CaptureMode
import app.recyclens.shared.domain.capture.IdGenerator
import app.recyclens.shared.platform.defaultApiBaseUrl
import app.recyclens.shared.platform.randomId
import app.recyclens.shared.ui.camera.CameraViewModel
import org.koin.core.context.startKoin
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.KoinAppDeclaration
import org.koin.dsl.module

val appModule =
    module {
        single { createRecyclensHttpClient() }
        single<AccessTokenProvider> { AccessTokenProvider { null } }
        single { RecyclensApi(client = get(), baseUrl = defaultApiBaseUrl(), accessTokenProvider = get()) }
        single<SqlDriver> { get<DatabaseDriverFactory>().createDriver() }
        single { createRecyclensDatabase(get()) }
        single<IdGenerator> { IdGenerator { randomId() } }
        single { ImageProcessingClient(api = get(), imageProcessor = get(), idGenerator = get()) }
        viewModel { (mode: CaptureMode) ->
            CameraViewModel(
                initialMode = mode,
                cameraSessionFactory = get(),
                permissionController = get(),
                locationProvider = get(),
                galleryPicker = get(),
                imageProcessor = get(),
                processingClient = get(),
            )
        }
    }

expect fun platformModule(): Module

fun initKoin(config: KoinAppDeclaration? = null) {
    startKoin {
        config?.invoke(this)
        modules(appModule, platformModule())
    }
}
