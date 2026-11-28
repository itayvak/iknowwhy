package com.itayvak.iknowwhy.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Single source of truth for tracked apps and the open-event log.
 *
 * Every confirmed open of a tracked app is stored as one raw row
 * (package + timestamp) so later features can aggregate however they like.
 */
class AppRepository private constructor(context: Context) {

    private val prefs = context.getSharedPreferences("tracked_apps", Context.MODE_PRIVATE)
    private val db = EventDbHelper(context)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _trackedApps = MutableStateFlow(
        prefs.getStringSet(KEY_TRACKED, emptySet()).orEmpty().toSet()
    )
    val trackedApps: StateFlow<Set<String>> = _trackedApps.asStateFlow()

    private val _openCounts = MutableStateFlow<Map<String, Int>>(emptyMap())
    val openCounts: StateFlow<Map<String, Int>> = _openCounts.asStateFlow()

    /** Bumped after every write so open screens re-read the log. */
    private val changes = MutableStateFlow(0)

    init {
        scope.launch { _openCounts.value = queryCounts() }
    }

    private val _gateTitle = MutableStateFlow(prefs.getString(KEY_GATE_TITLE, "").orEmpty())

    /** Custom text for the top of the gate; empty means "use the default". */
    val gateTitle: StateFlow<String> = _gateTitle.asStateFlow()

    fun setGateTitle(title: String) {
        _gateTitle.value = title
        prefs.edit().putString(KEY_GATE_TITLE, title).apply()
    }

    private val _overPlanAlert = MutableStateFlow(prefs.getBoolean(KEY_OVER_ALERT, true))

    /** Whether to vibrate and show a banner once when a session passes its planned time. */
    val overPlanAlert: StateFlow<Boolean> = _overPlanAlert.asStateFlow()

    fun setOverPlanAlert(enabled: Boolean) {
        _overPlanAlert.value = enabled
        prefs.edit().putBoolean(KEY_OVER_ALERT, enabled).apply()
    }

    private val _resumeWindowMinutes =
        MutableStateFlow(prefs.getInt(KEY_RESUME_MINUTES, DEFAULT_RESUME_MINUTES))

    /** How long after leaving a tracked app its session can still be continued; 0 = off. */
    val resumeWindowMinutes: StateFlow<Int> = _resumeWindowMinutes.asStateFlow()

    fun setResumeWindowMinutes(minutes: Int) {
        _resumeWindowMinutes.value = minutes
        prefs.edit().putInt(KEY_RESUME_MINUTES, minutes).apply()
    }

    /**
     * Deletes everything the app has saved: the open/session log, the tracked-apps list and
     * settings. A session in progress keeps running but no longer has a row to write to.
     */
    fun clearAllData() {
        prefs.edit().clear().apply()
        _trackedApps.value = emptySet()
        _gateTitle.value = ""
        _resumeWindowMinutes.value = DEFAULT_RESUME_MINUTES
        _overPlanAlert.value = true
        scope.launch {
            db.writableDatabase.apply {
                delete(TABLE_EDITS, null, null)
                delete(TABLE_EVENTS, null, null)
                // Restart ids from 1, as on a fresh install.
                delete("sqlite_sequence", "name IN (?, ?)", arrayOf(TABLE_EVENTS, TABLE_EDITS))
            }
            _openCounts.value = emptyMap()
            changes.update { it + 1 }
        }
    }

    fun setTracked(packageName: String, tracked: Boolean) {
        val updated = if (tracked) _trackedApps.value + packageName else _trackedApps.value - packageName
        _trackedApps.value = updated
        prefs.edit().putStringSet(KEY_TRACKED, updated).apply()
    }

    /**
     * Logs a confirmed open and returns its row id. [answers] is null for a quick open,
     * which skipped the gate's questions. Runs in the repository's own scope so the
     * write survives the caller (e.g. the accessibility service) being torn down.
     */
    fun logOpenAsync(
        packageName: String,
        answers: GateAnswers?,
        timestampMillis: Long = System.currentTimeMillis()
    ): Deferred<Long> = scope.async {
        val values = ContentValues().apply {
            put(COL_PACKAGE, packageName)
            put(COL_TIME, timestampMillis)
            put(COL_REASON, answers?.reason)
            put(COL_ALTERNATIVE, answers?.alternative)
            put(COL_MINUTES, answers?.intendedMinutes)
            put(COL_ACTUAL_MILLIS, 0L)
            put(COL_QUICK_OPEN, if (answers == null) 1 else 0)
        }
        val id = db.writableDatabase.insert(TABLE_EVENTS, null, values)
        _openCounts.value = queryCounts()
        changes.update { it + 1 }
        id
    }

    /** Stores how long the session that followed an open has lasted so far (or in total). */
    fun saveSessionDuration(eventId: Deferred<Long>, actualMillis: Long) {
        scope.launch {
            val values = ContentValues().apply { put(COL_ACTUAL_MILLIS, actualMillis) }
            db.writableDatabase.update(TABLE_EVENTS, values, "$COL_ID = ?", arrayOf(eventId.await().toString()))
            changes.update { it + 1 }
        }
    }

    /**
     * Corrects an open's tracked time. Recorded as a change in the edit log, so the time that was
     * originally recorded stays in [TABLE_EVENTS] untouched; views show the latest correction.
     */
    suspend fun editSessionTime(eventId: Long, newActualMillis: Long) = withContext(Dispatchers.IO) {
        val previous = queryEvent(eventId)?.actualMillis
        logEdit(eventId, EDIT_TIME, previous, newActualMillis)
        changes.update { it + 1 }
    }

    /**
     * Deletes an open from history, stats and counts. Recorded as a change in the edit log; the
     * original row stays in the database, only hidden.
     */
    suspend fun deleteOpen(eventId: Long) = withContext(Dispatchers.IO) {
        logEdit(eventId, EDIT_DELETE, previousValue = null, newValue = null)
        _openCounts.value = queryCounts()
        changes.update { it + 1 }
    }

    private fun logEdit(eventId: Long, kind: String, previousValue: Long?, newValue: Long?) {
        val values = ContentValues().apply {
            put(COL_EDIT_EVENT_ID, eventId)
            put(COL_EDIT_KIND, kind)
            put(COL_EDIT_PREVIOUS, previousValue)
            put(COL_EDIT_NEW, newValue)
            put(COL_EDIT_TIME, System.currentTimeMillis())
        }
        db.writableDatabase.insert(TABLE_EDITS, null, values)
    }

    /** Raw events, oldest first. Groundwork for future graphs. */
    suspend fun events(): List<OpenEvent> = withContext(Dispatchers.IO) {
        queryEvents(packageName = null, newestFirst = false)
    }

    /** One app's events, newest first; re-emits whenever the log changes. */
    fun eventsFor(packageName: String): Flow<List<OpenEvent>> =
        changes.map {
            withContext(Dispatchers.IO) {
                queryEvents(packageName, newestFirst = true)
            }
        }

    /**
     * Events as the user sees them: deleted opens left out, and the latest time correction (if
     * any) applied over the recorded time. [recordedActualMillis] keeps the original.
     */
    private fun queryEvents(packageName: String?, newestFirst: Boolean, eventId: Long? = null): List<OpenEvent> {
        val where = buildList {
            add(NOT_DELETED)
            if (packageName != null) add("e.$COL_PACKAGE = ?")
            if (eventId != null) add("e.$COL_ID = ?")
        }.joinToString(" AND ")
        val args = listOfNotNull(packageName, eventId?.toString()).toTypedArray()
        val sql = "SELECT e.$COL_ID, e.$COL_PACKAGE, e.$COL_TIME, e.$COL_REASON, e.$COL_ALTERNATIVE, " +
            "e.$COL_MINUTES, e.$COL_ACTUAL_MILLIS, e.$COL_QUICK_OPEN, " +
            "(SELECT x.$COL_EDIT_NEW FROM $TABLE_EDITS x WHERE x.$COL_EDIT_EVENT_ID = e.$COL_ID " +
            "AND x.$COL_EDIT_KIND = '$EDIT_TIME' ORDER BY x.$COL_EDIT_ID DESC LIMIT 1) " +
            "FROM $TABLE_EVENTS e WHERE $where ORDER BY e.$COL_TIME ${if (newestFirst) "DESC" else "ASC"}"
        return db.readableDatabase.rawQuery(sql, args).use { c ->
            buildList {
                while (c.moveToNext()) {
                    val recorded = if (c.isNull(6)) null else c.getLong(6)
                    val edited = if (c.isNull(8)) null else c.getLong(8)
                    add(
                        OpenEvent(
                            id = c.getLong(0),
                            packageName = c.getString(1),
                            timestampMillis = c.getLong(2),
                            reason = if (c.isNull(3)) null else c.getString(3),
                            alternative = if (c.isNull(4)) null else c.getString(4),
                            intendedMinutes = if (c.isNull(5)) null else c.getInt(5),
                            actualMillis = edited ?: recorded,
                            quickOpen = c.getInt(7) != 0,
                            recordedActualMillis = recorded,
                            timeEdited = edited != null
                        )
                    )
                }
            }
        }
    }

    private fun queryEvent(eventId: Long): OpenEvent? =
        queryEvents(packageName = null, newestFirst = false, eventId = eventId).firstOrNull()

    private fun queryCounts(): Map<String, Int> =
        db.readableDatabase.rawQuery(
            "SELECT e.$COL_PACKAGE, COUNT(*) FROM $TABLE_EVENTS e WHERE $NOT_DELETED GROUP BY e.$COL_PACKAGE", null
        ).use { c ->
            buildMap {
                while (c.moveToNext()) put(c.getString(0), c.getInt(1))
            }
        }

    private class EventDbHelper(context: Context) :
        SQLiteOpenHelper(context, "iknowwhy.db", null, 5) {
        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE $TABLE_EVENTS (" +
                    "$COL_ID INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    "$COL_PACKAGE TEXT NOT NULL, " +
                    "$COL_TIME INTEGER NOT NULL, " +
                    "$COL_REASON TEXT, " +
                    "$COL_ALTERNATIVE TEXT, " +
                    "$COL_MINUTES INTEGER, " +
                    "$COL_ACTUAL_MILLIS INTEGER, " +
                    "$COL_QUICK_OPEN INTEGER NOT NULL DEFAULT 0)"
            )
            db.execSQL("CREATE INDEX idx_events_package ON $TABLE_EVENTS($COL_PACKAGE)")
            db.execSQL("CREATE INDEX idx_events_time ON $TABLE_EVENTS($COL_TIME)")
            createEditsTable(db)
        }

        /**
         * Change log for corrections the user makes to their history. Rows in [TABLE_EVENTS] are
         * never rewritten by an edit, so the original recording is always kept.
         */
        private fun createEditsTable(db: SQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE $TABLE_EDITS (" +
                    "$COL_EDIT_ID INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    "$COL_EDIT_EVENT_ID INTEGER NOT NULL, " +
                    "$COL_EDIT_KIND TEXT NOT NULL, " +
                    "$COL_EDIT_PREVIOUS INTEGER, " +
                    "$COL_EDIT_NEW INTEGER, " +
                    "$COL_EDIT_TIME INTEGER NOT NULL)"
            )
            db.execSQL("CREATE INDEX idx_edits_event ON $TABLE_EDITS($COL_EDIT_EVENT_ID)")
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
            // v1 rows predate the gate form, so their answer columns stay NULL.
            if (oldVersion < 2) {
                db.execSQL("ALTER TABLE $TABLE_EVENTS ADD COLUMN $COL_REASON TEXT")
                db.execSQL("ALTER TABLE $TABLE_EVENTS ADD COLUMN $COL_ALTERNATIVE TEXT")
                db.execSQL("ALTER TABLE $TABLE_EVENTS ADD COLUMN $COL_MINUTES INTEGER")
            }
            // Rows before v3 had no session timing, so their actual duration stays NULL.
            if (oldVersion < 3) {
                db.execSQL("ALTER TABLE $TABLE_EVENTS ADD COLUMN $COL_ACTUAL_MILLIS INTEGER")
            }
            if (oldVersion < 4) {
                db.execSQL("ALTER TABLE $TABLE_EVENTS ADD COLUMN $COL_QUICK_OPEN INTEGER NOT NULL DEFAULT 0")
            }
            if (oldVersion < 5) createEditsTable(db)
        }
    }

    companion object {
        private const val KEY_TRACKED = "packages"
        private const val KEY_GATE_TITLE = "gate_title"
        private const val KEY_RESUME_MINUTES = "resume_window_minutes"
        private const val KEY_OVER_ALERT = "over_plan_alert"
        const val DEFAULT_RESUME_MINUTES = 3
        const val MAX_GATE_TITLE_LENGTH = 80
        private const val TABLE_EVENTS = "open_events"
        private const val COL_ID = "id"
        private const val COL_PACKAGE = "package_name"
        private const val COL_TIME = "timestamp_millis"
        private const val COL_REASON = "reason"
        private const val COL_ALTERNATIVE = "alternative"
        private const val COL_MINUTES = "intended_minutes"
        private const val COL_ACTUAL_MILLIS = "actual_millis"
        private const val COL_QUICK_OPEN = "quick_open"

        private const val TABLE_EDITS = "event_edits"
        private const val COL_EDIT_ID = "id"
        private const val COL_EDIT_EVENT_ID = "event_id"
        private const val COL_EDIT_KIND = "kind"
        private const val COL_EDIT_PREVIOUS = "previous_value"
        private const val COL_EDIT_NEW = "new_value"
        private const val COL_EDIT_TIME = "edited_at_millis"
        private const val EDIT_TIME = "time"
        private const val EDIT_DELETE = "delete"

        /** Filter for the events table aliased as `e`: leaves out opens the user deleted. */
        private const val NOT_DELETED =
            "NOT EXISTS (SELECT 1 FROM $TABLE_EDITS d WHERE d.$COL_EDIT_EVENT_ID = e.$COL_ID AND d.$COL_EDIT_KIND = '$EDIT_DELETE')"

        @Volatile
        private var instance: AppRepository? = null

        fun get(context: Context): AppRepository =
            instance ?: synchronized(this) {
                instance ?: AppRepository(context.applicationContext).also { instance = it }
            }
    }
}

/**
 * One confirmed open. Answer fields are null for events logged before the gate form existed;
 * [actualMillis] is null for events logged before session timing existed.
 * A [quickOpen] skipped the questions, so it has no answers but is still timed.
 * [actualMillis] includes the user's latest correction; [recordedActualMillis] is what was
 * originally recorded, and [timeEdited] says whether a correction applies.
 */
data class OpenEvent(
    val id: Long,
    val packageName: String,
    val timestampMillis: Long,
    val reason: String?,
    val alternative: String?,
    val intendedMinutes: Int?,
    val actualMillis: Long?,
    val quickOpen: Boolean = false,
    val recordedActualMillis: Long? = actualMillis,
    val timeEdited: Boolean = false
)
