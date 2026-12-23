package app.recyclens.shared.data.db

import app.cash.sqldelight.db.SqlDriver
import app.recyclens.shared.db.RecyclensDatabase

fun createRecyclensDatabase(driver: SqlDriver): RecyclensDatabase = RecyclensDatabase(driver)
