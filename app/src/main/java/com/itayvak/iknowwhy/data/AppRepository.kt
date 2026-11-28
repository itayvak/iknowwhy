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
                delete(TABLE_EVENTS, null, null)
                // Restart ids from 1, as on a fresh install.
                delete("sqlite_sequence", "name = ?", arrayOf(TABLE_EVENTS))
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

    /** Raw events, oldest first. Groundwork for future graphs. */
    suspend fun events(): List<OpenEvent> = withContext(Dispatchers.IO) {
        queryEvents(selection = null, args = null, order = "$COL_TIME ASC")
    }

    /** One app's events, newest first; re-emits whenever the log changes. */
    fun eventsFor(packageName: String): Flow<List<OpenEvent>> =
        changes.map {
            withContext(Dispatchers.IO) {
                queryEvents("$COL_PACKAGE = ?", arrayOf(packageName), "$COL_TIME DESC")
            }
        }

    private fun queryEvents(selection: String?, args: Array<String>?, order: String): List<OpenEvent> =
        db.readableDatabase.query(
            TABLE_EVENTS,
            arrayOf(COL_ID, COL_PACKAGE, COL_TIME, COL_REASON, COL_ALTERNATIVE, COL_MINUTES, COL_ACTUAL_MILLIS, COL_QUICK_OPEN),
            selection, args, null, null, order
        ).use { c ->
            buildList {
                while (c.moveToNext()) {
                    add(
                        OpenEvent(
                            id = c.getLong(0),
                            packageName = c.getString(1),
                            timestampMillis = c.getLong(2),
                            reason = if (c.isNull(3)) null else c.getString(3),
                            alternative = if (c.isNull(4)) null else c.getString(4),
                            intendedMinutes = if (c.isNull(5)) null else c.getInt(5),
                            actualMillis = if (c.isNull(6)) null else c.getLong(6),
                            quickOpen = c.getInt(7) != 0
                        )
                    )
                }
            }
        }

    private fun queryCounts(): Map<String, Int> =
        db.readableDatabase.rawQuery(
            "SELECT $COL_PACKAGE, COUNT(*) FROM $TABLE_EVENTS GROUP BY $COL_PACKAGE", null
        ).use { c ->
            buildMap {
                while (c.moveToNext()) put(c.getString(0), c.getInt(1))
            }
        }

    private class EventDbHelper(context: Context) :
        SQLiteOpenHelper(context, "iknowwhy.db", null, 4) {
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
 */
data class OpenEvent(
    val id: Long,
    val packageName: String,
    val timestampMillis: Long,
    val reason: String?,
    val alternative: String?,
    val intendedMinutes: Int?,
    val actualMillis: Long?,
    val quickOpen: Boolean = false
)
