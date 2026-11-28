package com.itayvak.iknowwhy.ui

import android.app.Application
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.itayvak.iknowwhy.data.AppRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class InstalledApp(val packageName: String, val label: String)

class AppListViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = AppRepository.get(application)

    private val _apps = MutableStateFlow<List<InstalledApp>?>(null)
    val apps: StateFlow<List<InstalledApp>?> = _apps.asStateFlow()

    val trackedApps = repository.trackedApps
    val openCounts = repository.openCounts
    val gateTitle = repository.gateTitle

    fun setGateTitle(title: String) = repository.setGateTitle(title)

    val resumeWindowMinutes = repository.resumeWindowMinutes

    fun setResumeWindowMinutes(minutes: Int) = repository.setResumeWindowMinutes(minutes)

    val overPlanAlert = repository.overPlanAlert

    fun setOverPlanAlert(enabled: Boolean) = repository.setOverPlanAlert(enabled)

    fun clearAllData() = repository.clearAllData()

    val icons = AppIconLoader(
        packageManager = application.packageManager,
        iconSizePx = (48 * application.resources.displayMetrics.density).toInt()
    )

    init {
        viewModelScope.launch {
            val loaded = loadApps()
            _apps.value = loaded
            // Show the list first, then warm the icon cache so scrolling never waits on a load.
            loaded.forEach { icons.load(it.packageName) }
        }
    }

    fun setTracked(packageName: String, tracked: Boolean) =
        repository.setTracked(packageName, tracked)

    fun history(packageName: String) = repository.eventsFor(packageName)

    fun editSessionTime(eventId: Long, actualMillis: Long) {
        viewModelScope.launch { repository.editSessionTime(eventId, actualMillis) }
    }

    fun deleteOpen(eventId: Long) {
        viewModelScope.launch { repository.deleteOpen(eventId) }
    }

    /** Labels only; icons are loaded per visible row by [AppIconLoader]. */
    private suspend fun loadApps(): List<InstalledApp> = withContext(Dispatchers.IO) {
        val app = getApplication<Application>()
        val pm = app.packageManager
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)

        pm.queryIntentActivities(launcherIntent, 0)
            .asSequence()
            .map { it.activityInfo }
            .filter { it.packageName != app.packageName }
            .distinctBy { it.packageName }
            .map { info -> InstalledApp(info.packageName, info.loadLabel(pm).toString()) }
            .sortedBy { it.label.lowercase() }
            .toList()
    }
}
