plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.kotlin.multiplatform.library) apply false
    alias(libs.plugins.kotlin.multiplatform) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.compose.multiplatform) apply false
    alias(libs.plugins.compose.compiler) apply false
    alias(libs.plugins.sqldelight) apply false
    alias(libs.plugins.ktlint) apply false
    alias(libs.plugins.detekt) apply false
}

subprojects {
    apply(plugin = "org.jlleitschuh.gradle.ktlint")
    apply(plugin = "dev.detekt")

    extensions.configure<org.jlleitschuh.gradle.ktlint.KtlintExtension> {
        android.set(true)
        filter {
            exclude { entry ->
                val path = entry.file.path
                path.contains("\\generated\\") ||
                    path.contains("/generated/") ||
                    path.contains("\\build\\") ||
                    path.contains("/build/")
            }
        }
    }

    extensions.configure<dev.detekt.gradle.extensions.DetektExtension> {
        buildUponDefaultConfig = true
        config.setFrom(rootProject.file("app/detekt.yml"))
        parallel = true
        source.setFrom(
            files(
                "src/commonMain/kotlin",
                "src/commonTest/kotlin",
                "src/androidMain/kotlin",
                "src/androidHostTest/kotlin",
                "src/iosMain/kotlin",
                "src/main/kotlin",
            ).filter { it.exists() },
        )
    }

    tasks.withType<dev.detekt.gradle.Detekt>().configureEach {
        exclude("**/generated/**")
        exclude("**/build/**")
    }
}

tasks.register("ktlintCheck") {
    dependsOn(subprojects.map { it.tasks.named("ktlintCheck") })
}

tasks.register("detekt") {
    dependsOn(subprojects.map { it.tasks.named("detekt") })
}
