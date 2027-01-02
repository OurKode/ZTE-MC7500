package com.example.odumonitor.data.local

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.util.Log
import com.example.odumonitor.data.model.OduSignalState

import java.io.File

data class StorageStats(
    val sizeBytes: Long = 0L,
    val sampleCount: Long = 0L
)

class OduDatabaseHelper(context: Context) : SQLiteOpenHelper(context.applicationContext, DATABASE_NAME, null, DATABASE_VERSION) {

    private val appContext = context.applicationContext
    private val bucketCache = HistoryBucketCache()

    companion object {
        private const val TAG = "OduDatabaseHelper"
        private const val DATABASE_NAME = "odu_monitor.db"
        private const val DATABASE_VERSION = 3

        @Volatile
        private var instance: OduDatabaseHelper? = null

        fun getInstance(context: Context): OduDatabaseHelper =
            instance ?: synchronized(this) {
                instance ?: OduDatabaseHelper(context.applicationContext).also { instance = it }
            }

        private const val TABLE_HISTORY = "signal_history"
        private const val COLUMN_ID = "id"
        private const val COLUMN_TIMESTAMP = "timestamp"
        private const val COLUMN_IS_CONNECTED = "is_connected"
        private const val COLUMN_CONNECTION_TYPE = "connection_type"
        private const val COLUMN_PROVIDER = "provider"
        private const val COLUMN_SIGNAL_BAR = "signal_bar"
        private const val COLUMN_LTE_RSRP = "lte_rsrp"
        private const val COLUMN_LTE_RSRQ = "lte_rsrq"
        private const val COLUMN_LTE_SINR = "lte_sinr"
        private const val COLUMN_LTE_BAND = "lte_band"
        private const val COLUMN_LTE_PCI = "lte_pci"
        private const val COLUMN_LTE_CELL_ID = "lte_cell_id"
        private const val COLUMN_NR_RSRP = "nr_rsrp"
        private const val COLUMN_NR_RSRQ = "nr_rsrq"
        private const val COLUMN_NR_SINR = "nr_sinr"
        private const val COLUMN_NR_BAND = "nr_band"
        private const val COLUMN_NR_PCI = "nr_pci"
        private const val COLUMN_NR_CELL_ID = "nr_cell_id"
        private const val COLUMN_IS_CA_ACTIVE = "is_ca_active"
        private const val COLUMN_CA_DETAILS = "ca_details"
        private const val COLUMN_DOWN_RATE_BYTES = "realtime_down_rate_bytes"
        private const val COLUMN_UP_RATE_BYTES = "realtime_up_rate_bytes"
        private const val COLUMN_TRAFFIC_AVAILABLE = "traffic_available"
    }

    init {
        // The foreground service and the dashboard each open this database; WAL lets
        // the chart read while the poller writes instead of serializing on one lock.
        setWriteAheadLoggingEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        val createTableQuery = """
            CREATE TABLE $TABLE_HISTORY (
                $COLUMN_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COLUMN_TIMESTAMP INTEGER NOT NULL,
                $COLUMN_IS_CONNECTED INTEGER NOT NULL,
                $COLUMN_CONNECTION_TYPE TEXT,
                $COLUMN_PROVIDER TEXT,
                $COLUMN_SIGNAL_BAR INTEGER,
                $COLUMN_LTE_RSRP INTEGER,
                $COLUMN_LTE_RSRQ INTEGER,
                $COLUMN_LTE_SINR REAL,
                $COLUMN_LTE_BAND TEXT,
                $COLUMN_LTE_PCI INTEGER,
                $COLUMN_LTE_CELL_ID INTEGER,
                $COLUMN_NR_RSRP INTEGER,
                $COLUMN_NR_RSRQ INTEGER,
                $COLUMN_NR_SINR REAL,
                $COLUMN_NR_BAND TEXT,
                $COLUMN_NR_PCI INTEGER,
                $COLUMN_NR_CELL_ID INTEGER,
                $COLUMN_IS_CA_ACTIVE INTEGER,
                $COLUMN_CA_DETAILS TEXT,
                $COLUMN_DOWN_RATE_BYTES INTEGER DEFAULT 0,
                $COLUMN_UP_RATE_BYTES INTEGER DEFAULT 0,
                $COLUMN_TRAFFIC_AVAILABLE INTEGER NOT NULL DEFAULT 0
            )
        """.trimIndent()
        db.execSQL(createTableQuery)
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_signal_history_timestamp ON $TABLE_HISTORY($COLUMN_TIMESTAMP)")
    }

    private fun execMigration(db: SQLiteDatabase, sql: String) {
        try {
            db.execSQL(sql)
        } catch (e: Exception) {
            Log.w(TAG, "Migration step failed: ${e.javaClass.simpleName}", e)
        }
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            execMigration(db, "ALTER TABLE $TABLE_HISTORY ADD COLUMN $COLUMN_DOWN_RATE_BYTES INTEGER DEFAULT 0")
            execMigration(db, "ALTER TABLE $TABLE_HISTORY ADD COLUMN $COLUMN_UP_RATE_BYTES INTEGER DEFAULT 0")
            execMigration(db, "CREATE INDEX IF NOT EXISTS idx_signal_history_timestamp ON $TABLE_HISTORY($COLUMN_TIMESTAMP)")
        }
        if (oldVersion < 3) {
            execMigration(db, "ALTER TABLE $TABLE_HISTORY ADD COLUMN $COLUMN_TRAFFIC_AVAILABLE INTEGER NOT NULL DEFAULT 0")
            // Backfill only rows with positive rates as sampled traffic.
            execMigration(
                db,
                "UPDATE $TABLE_HISTORY SET $COLUMN_TRAFFIC_AVAILABLE = 1 " +
                    "WHERE $COLUMN_DOWN_RATE_BYTES > 0 OR $COLUMN_UP_RATE_BYTES > 0"
            )
        }
    }

    fun insertSignal(state: OduSignalState): Boolean {
        val db = writableDatabase
        val values = ContentValues().apply {
            put(COLUMN_TIMESTAMP, state.lastUpdated)
            put(COLUMN_IS_CONNECTED, if (state.isConnected) 1 else 0)
            put(COLUMN_CONNECTION_TYPE, state.connectionType)
            put(COLUMN_PROVIDER, state.provider)
            put(COLUMN_SIGNAL_BAR, state.signalBar)
            put(COLUMN_LTE_RSRP, state.lteRsrp)
            put(COLUMN_LTE_RSRQ, state.lteRsrq)
            put(COLUMN_LTE_SINR, state.lteSinr)
            put(COLUMN_LTE_BAND, state.lteBand)
            put(COLUMN_LTE_PCI, state.ltePci)
            put(COLUMN_LTE_CELL_ID, state.lteCellId)
            put(COLUMN_NR_RSRP, state.nrRsrp)
            put(COLUMN_NR_RSRQ, state.nrRsrq)
            put(COLUMN_NR_SINR, state.nrSinr)
            put(COLUMN_NR_BAND, state.nrBand)
            put(COLUMN_NR_PCI, state.nrPci)
            put(COLUMN_NR_CELL_ID, state.nrCellId)
            put(COLUMN_IS_CA_ACTIVE, if (state.isCaActive) 1 else 0)
            put(COLUMN_CA_DETAILS, state.caDetails)
            put(COLUMN_DOWN_RATE_BYTES, state.downloadSpeedBps)
            put(COLUMN_UP_RATE_BYTES, state.uploadSpeedBps)
            put(COLUMN_TRAFFIC_AVAILABLE, if (state.trafficAvailable) 1 else 0)
        }
        val inserted = db.insert(TABLE_HISTORY, null, values) != -1L
        if (inserted) {
            bucketCache.invalidateIfCovered(state.lastUpdated)
        }
        return inserted
    }

    private class CursorIndices(c: Cursor) {
        val isConnected = c.getColumnIndexOrThrow(COLUMN_IS_CONNECTED)
        val connectionType = c.getColumnIndexOrThrow(COLUMN_CONNECTION_TYPE)
        val provider = c.getColumnIndexOrThrow(COLUMN_PROVIDER)
        val signalBar = c.getColumnIndexOrThrow(COLUMN_SIGNAL_BAR)
        val lteRsrp = c.getColumnIndexOrThrow(COLUMN_LTE_RSRP)
        val lteRsrq = c.getColumnIndexOrThrow(COLUMN_LTE_RSRQ)
        val lteSinr = c.getColumnIndexOrThrow(COLUMN_LTE_SINR)
        val lteBand = c.getColumnIndexOrThrow(COLUMN_LTE_BAND)
        val ltePci = c.getColumnIndexOrThrow(COLUMN_LTE_PCI)
        val lteCellId = c.getColumnIndexOrThrow(COLUMN_LTE_CELL_ID)
        val nrRsrp = c.getColumnIndexOrThrow(COLUMN_NR_RSRP)
        val nrRsrq = c.getColumnIndexOrThrow(COLUMN_NR_RSRQ)
        val nrSinr = c.getColumnIndexOrThrow(COLUMN_NR_SINR)
        val nrBand = c.getColumnIndexOrThrow(COLUMN_NR_BAND)
        val nrPci = c.getColumnIndexOrThrow(COLUMN_NR_PCI)
        val nrCellId = c.getColumnIndexOrThrow(COLUMN_NR_CELL_ID)
        val isCaActive = c.getColumnIndexOrThrow(COLUMN_IS_CA_ACTIVE)
        val caDetails = c.getColumnIndexOrThrow(COLUMN_CA_DETAILS)
        val downRate = c.getColumnIndex(COLUMN_DOWN_RATE_BYTES)
        val upRate = c.getColumnIndex(COLUMN_UP_RATE_BYTES)
        val trafficAvailable = c.getColumnIndex(COLUMN_TRAFFIC_AVAILABLE)
        val timestamp = c.getColumnIndexOrThrow(COLUMN_TIMESTAMP)

        fun readRow(c: Cursor): OduSignalState = OduSignalState(
            isConnected = c.getInt(isConnected) == 1,
            connectionType = c.getString(connectionType) ?: "",
            provider = c.getString(provider) ?: "-",
            signalBar = c.getInt(signalBar),
            lteRsrp = c.getInt(lteRsrp),
            lteRsrq = c.getInt(lteRsrq),
            lteSinr = c.getFloat(lteSinr),
            lteBand = c.getString(lteBand) ?: "-",
            ltePci = c.getInt(ltePci),
            lteCellId = c.getLong(lteCellId),
            nrRsrp = c.getInt(nrRsrp),
            nrRsrq = c.getInt(nrRsrq),
            nrSinr = c.getFloat(nrSinr),
            nrBand = c.getString(nrBand) ?: "-",
            nrPci = c.getInt(nrPci),
            nrCellId = c.getLong(nrCellId),
            isCaActive = c.getInt(isCaActive) == 1,
            caDetails = c.getString(caDetails) ?: "-",
            downloadSpeedBps = if (downRate >= 0) c.getLong(downRate) else 0L,
            uploadSpeedBps = if (upRate >= 0) c.getLong(upRate) else 0L,
            trafficAvailable = trafficAvailable >= 0 && c.getInt(trafficAvailable) == 1,
            errorMessage = null,
            lastUpdated = c.getLong(timestamp)
        )
    }

    fun getHistory(limit: Int = 200): List<OduSignalState> {
        val list = mutableListOf<OduSignalState>()
        val db = readableDatabase
        val cursor = db.query(
            TABLE_HISTORY,
            null,
            null,
            null,
            null,
            null,
            "$COLUMN_TIMESTAMP DESC",
            limit.toString()
        )

        cursor.use { c ->
            if (c.moveToFirst()) {
                val idx = CursorIndices(c)
                do {
                    list.add(idx.readRow(c))
                } while (c.moveToNext())
            }
        }
        return list
    }

    /**
     * Fetches connected history within the requested window in chronological order,
     * aggregating into fixed wall-clock buckets in SQLite and caching completed buckets.
     */
    fun getHistorySince(
        sinceTimestampMs: Long,
        windowDurationMs: Long = 5 * 60 * 1000L,
        maxPoints: Int = 60
    ): List<OduSignalState> {
        val db = readableDatabase
        val bucketSizeMs = (windowDurationMs / maxPoints.coerceAtLeast(1)).coerceAtLeast(1000L)

        if (bucketSizeMs <= 1000L) {
            val rawList = mutableListOf<OduSignalState>()
            val latestLimit = maxPoints.coerceAtLeast(1) * 2
            val cursor = db.rawQuery(
                """
                SELECT * FROM (
                    SELECT * FROM $TABLE_HISTORY
                    WHERE $COLUMN_TIMESTAMP >= ? AND $COLUMN_IS_CONNECTED = 1
                    ORDER BY $COLUMN_TIMESTAMP DESC
                    LIMIT ?
                ) ORDER BY $COLUMN_TIMESTAMP ASC
                """.trimIndent(),
                arrayOf(sinceTimestampMs.toString(), latestLimit.toString())
            )
            cursor.use { c ->
                if (c.moveToFirst()) {
                    val idx = CursorIndices(c)
                    do {
                        rawList.add(idx.readRow(c))
                    } while (c.moveToNext())
                }
            }
            return rawList
        }

        val nowMs = System.currentTimeMillis()
        val plan = bucketCache.plan(sinceTimestampMs, nowMs, bucketSizeMs)

        if (plan.firstBucketId == plan.currentBucketId) {
            return finalizeBuckets(
                queryBuckets(db, sinceTimestampMs, endExclusiveMs = null, bucketSizeMs = bucketSizeMs)
            )
        }

        val firstBucket = queryBuckets(
            db = db,
            startInclusiveMs = sinceTimestampMs,
            endExclusiveMs = (plan.firstBucketId + 1) * bucketSizeMs,
            bucketSizeMs = bucketSizeMs
        ).firstOrNull()

        val fetchedCompleted = if (plan.missingRanges.isEmpty()) {
            emptyList()
        } else {
            buildList {
                for (range in plan.missingRanges) {
                    addAll(
                        queryBuckets(
                            db = db,
                            startInclusiveMs = range.first * bucketSizeMs,
                            endExclusiveMs = (range.last + 1) * bucketSizeMs,
                            bucketSizeMs = bucketSizeMs
                        )
                    )
                }
            }
        }

        val currentBucket = queryBuckets(
            db = db,
            startInclusiveMs = plan.currentBucketId * bucketSizeMs,
            endExclusiveMs = null,
            bucketSizeMs = bucketSizeMs
        ).lastOrNull()

        return bucketCache.commitAndAssemble(plan, fetchedCompleted, firstBucket, currentBucket)
            ?: finalizeBuckets(
                queryBuckets(db, sinceTimestampMs, endExclusiveMs = null, bucketSizeMs = bucketSizeMs)
            )
    }

    private fun queryBuckets(
        db: SQLiteDatabase,
        startInclusiveMs: Long,
        endExclusiveMs: Long?,
        bucketSizeMs: Long
    ): List<HistoryBucketEntry> {
        val upperBoundClause = if (endExclusiveMs != null) "AND $COLUMN_TIMESTAMP < ?" else ""
        val sql = """
            SELECT
                ($COLUMN_TIMESTAMP / ?) AS bucket_id,
                MAX($COLUMN_TIMESTAMP) AS max_ts,
                AVG(CASE WHEN $COLUMN_LTE_RSRP != 0 THEN $COLUMN_LTE_RSRP END) AS avg_lte_rsrp,
                AVG($COLUMN_LTE_RSRQ) AS avg_lte_rsrq,
                AVG($COLUMN_LTE_SINR) AS avg_lte_sinr,
                AVG(CASE WHEN $COLUMN_NR_RSRP != 0 THEN $COLUMN_NR_RSRP END) AS avg_nr_rsrp,
                AVG($COLUMN_NR_RSRQ) AS avg_nr_rsrq,
                AVG($COLUMN_NR_SINR) AS avg_nr_sinr,
                MAX($COLUMN_TRAFFIC_AVAILABLE) AS has_traffic,
                AVG(CASE WHEN $COLUMN_TRAFFIC_AVAILABLE = 1 THEN $COLUMN_DOWN_RATE_BYTES END) AS avg_down,
                AVG(CASE WHEN $COLUMN_TRAFFIC_AVAILABLE = 1 THEN $COLUMN_UP_RATE_BYTES END) AS avg_up
            FROM $TABLE_HISTORY
            WHERE $COLUMN_TIMESTAMP >= ? $upperBoundClause AND $COLUMN_IS_CONNECTED = 1
            GROUP BY bucket_id
            ORDER BY bucket_id ASC
        """.trimIndent()

        val args = if (endExclusiveMs != null) {
            arrayOf(bucketSizeMs.toString(), startInclusiveMs.toString(), endExclusiveMs.toString())
        } else {
            arrayOf(bucketSizeMs.toString(), startInclusiveMs.toString())
        }

        val entries = mutableListOf<HistoryBucketEntry>()
        db.rawQuery(sql, args).use { c ->
            while (c.moveToNext()) {
                val bucketId = c.getLong(0)
                val maxTs = c.getLong(1)
                val hasTraffic = c.getInt(8) == 1
                entries.add(
                    HistoryBucketEntry(
                        bucketId = bucketId,
                        maxTs = maxTs,
                        state = OduSignalState(
                            isConnected = true,
                            lteRsrp = if (c.isNull(2)) 0 else c.getDouble(2).toInt(),
                            lteRsrq = c.getDouble(3).toInt(),
                            lteSinr = c.getFloat(4),
                            nrRsrp = if (c.isNull(5)) 0 else c.getDouble(5).toInt(),
                            nrRsrq = c.getDouble(6).toInt(),
                            nrSinr = c.getFloat(7),
                            trafficAvailable = hasTraffic,
                            downloadSpeedBps = if (hasTraffic && !c.isNull(9)) c.getDouble(9).toLong() else 0L,
                            uploadSpeedBps = if (hasTraffic && !c.isNull(10)) c.getDouble(10).toLong() else 0L,
                            errorMessage = null,
                            lastUpdated = bucketId * bucketSizeMs + (bucketSizeMs / 2)
                        )
                    )
                )
            }
        }
        return entries
    }

    private fun finalizeBuckets(entries: List<HistoryBucketEntry>): List<OduSignalState> {
        if (entries.isEmpty()) return emptyList()
        val lastIndex = entries.lastIndex
        return entries.mapIndexed { index, entry ->
            if (index == lastIndex) entry.state.copy(lastUpdated = entry.maxTs) else entry.state
        }
    }

    fun pruneOldHistory(retention: HistoryRetention): Int {
        val cutoffTimestamp = System.currentTimeMillis() - retention.durationMillis
        val db = writableDatabase
        val deleted = db.delete(TABLE_HISTORY, "$COLUMN_TIMESTAMP < ?", arrayOf(cutoffTimestamp.toString()))
        if (deleted > 0) {
            bucketCache.invalidateAll()
        }
        return deleted
    }

    fun clearAllHistory(): Int {
        val db = writableDatabase
        val deleted = db.delete(TABLE_HISTORY, null, null)
        bucketCache.invalidateAll()
        try {
            db.rawQuery("PRAGMA wal_checkpoint(TRUNCATE)", null).use { it.moveToFirst() }
            db.execSQL("VACUUM")
            db.rawQuery("PRAGMA wal_checkpoint(TRUNCATE)", null).use { it.moveToFirst() }
        } catch (e: Exception) {
            Log.w(TAG, "Post-clear maintenance failed: ${e.javaClass.simpleName}", e)
        }
        return deleted
    }

    fun getStorageStats(): StorageStats {
        val db = readableDatabase
        val count = db.rawQuery("SELECT COUNT(*) FROM $TABLE_HISTORY", null).use { c ->
            if (c.moveToFirst()) c.getLong(0) else 0L
        }
        val dbFile = appContext.getDatabasePath(DATABASE_NAME)
        val totalBytes = listOf(
            dbFile,
            File(dbFile.path + "-wal"),
            File(dbFile.path + "-shm")
        ).sumOf { if (it.exists()) it.length() else 0L }
        return StorageStats(sizeBytes = totalBytes, sampleCount = count)
    }
}
