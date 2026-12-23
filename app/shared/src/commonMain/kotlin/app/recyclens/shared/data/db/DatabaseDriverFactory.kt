package app.recyclens.shared.data.db

import app.cash.sqldelight.db.SqlDriver

fun interface DatabaseDriverFactory {
    fun createDriver(): SqlDriver
}
