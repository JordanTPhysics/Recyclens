package app.recyclens.shared.db

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import app.recyclens.shared.data.db.createRecyclensDatabase
import kotlin.test.Test
import kotlin.test.assertEquals

class ScanHistoryStoreTest {
    @Test
    fun savedScanRoundTrip() {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        RecyclensDatabase.Schema.create(driver)
        val database = createRecyclensDatabase(driver)

        database.recyclensDatabaseQueries.insertScan(
            id = "scan-1",
            status = "complete",
            saved = true,
            insight_json = """{"schema_version":1}""",
            created_at = "2026-12-20T00:00:00Z",
        )

        val saved = database.recyclensDatabaseQueries.selectSavedScans().executeAsList()
        assertEquals(1, saved.size)
        assertEquals("scan-1", saved.single().id)

        driver.close()
    }
}
