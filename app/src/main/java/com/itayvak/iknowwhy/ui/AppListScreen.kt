package com.itayvak.iknowwhy.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItem
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.itayvak.iknowwhy.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppListScreen(
    accessibilityEnabled: Boolean,
    notificationsEnabled: Boolean,
    onAllowNotifications: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onTrackedAppClick: (InstalledApp) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AppListViewModel = viewModel()
) {
    val apps by viewModel.apps.collectAsState()
    val tracked by viewModel.trackedApps.collectAsState()
    val counts by viewModel.openCounts.collectAsState()
    var query by rememberSaveable { mutableStateOf("") }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val resources = LocalContext.current.resources

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            // Search sits under the title so it stays visible once the large title collapses.
            Column(Modifier.background(MaterialTheme.colorScheme.surface)) {
                LargeTopAppBar(
                    title = { Text(stringResource(R.string.app_name)) },
                    actions = {
                        IconButton(onClick = onOpenSettings) {
                            Icon(
                                painterResource(R.drawable.ic_settings),
                                contentDescription = stringResource(R.string.settings_title)
                            )
                        }
                    },
                    scrollBehavior = scrollBehavior,
                    colors = TopAppBarDefaults.topAppBarColors(
                        scrolledContainerColor = MaterialTheme.colorScheme.surface
                    )
                )
                SearchField(
                    query = query,
                    onQueryChange = { query = it },
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp)
                )
            }
        }
    ) { innerPadding ->
        val list = apps
        if (list == null) {
            Box(Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        val needle = query.trim()
        val filtered = if (needle.isEmpty()) list else list.filter { it.label.contains(needle, ignoreCase = true) }
        val (trackedList, otherList) = filtered.partition { it.packageName in tracked }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = innerPadding.calculateTopPadding(),
                bottom = innerPadding.calculateBottomPadding() + 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (!accessibilityEnabled) {
                item(key = "access") {
                    SetupCard(
                        title = stringResource(R.string.access_needed_title),
                        body = stringResource(R.string.access_needed_body),
                        action = stringResource(R.string.access_open_settings),
                        onAction = onOpenAccessibilitySettings
                    )
                }
            }
            if (!notificationsEnabled) {
                item(key = "notifications") {
                    SetupCard(
                        title = stringResource(R.string.notif_needed_title),
                        body = stringResource(R.string.notif_needed_body),
                        action = stringResource(R.string.notif_allow),
                        onAction = onAllowNotifications
                    )
                }
            }
            if (trackedList.isNotEmpty()) {
                item(key = "header_tracked") { SectionHeader(stringResource(R.string.tracked_apps)) }
                items(trackedList, key = { "t_" + it.packageName }) { app ->
                    val count = counts[app.packageName] ?: 0
                    AppRow(
                        app = app,
                        icons = viewModel.icons,
                        checked = true,
                        supporting = resources.getQuantityString(R.plurals.opened_count, count, count),
                        onCheckedChange = { viewModel.setTracked(app.packageName, it) },
                        onClick = { onTrackedAppClick(app) }
                    )
                }
            }
            if (filtered.isEmpty()) {
                item(key = "no_results") {
                    Text(
                        text = stringResource(R.string.search_no_results, needle),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth().padding(32.dp),
                        textAlign = TextAlign.Center
                    )
                }
                return@LazyColumn
            }
            if (otherList.isNotEmpty()) {
                item(key = "header_all") { SectionHeader(stringResource(R.string.all_apps)) }
            }
            items(otherList, key = { "a_" + it.packageName }) { app ->
                AppRow(
                    app = app,
                    icons = viewModel.icons,
                    checked = false,
                    supporting = null,
                    onCheckedChange = { viewModel.setTracked(app.packageName, it) }
                )
            }
        }
    }
}

@Composable
private fun SetupCard(title: String, body: String, action: String, onAction: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Spacer(Modifier.height(4.dp))
            Text(
                body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Spacer(Modifier.height(12.dp))
            Button(onClick = onAction) {
                Text(action)
            }
        }
    }
}

@Composable
private fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current
    TextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier.fillMaxWidth(),
        placeholder = { Text(stringResource(R.string.search_apps)) },
        leadingIcon = { Icon(painterResource(R.drawable.ic_search), contentDescription = null) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(
                        painterResource(R.drawable.ic_close),
                        contentDescription = stringResource(R.string.search_clear)
                    )
                }
            }
        },
        singleLine = true,
        shape = CircleShape,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent
        ),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() })
    )
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp)
    )
}

@Composable
private fun AppRow(
    app: InstalledApp,
    icons: AppIconLoader,
    checked: Boolean,
    supporting: String?,
    onCheckedChange: (Boolean) -> Unit,
    onClick: (() -> Unit)? = null
) {
    ListItem(
        modifier = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier,
        headlineContent = { Text(app.label) },
        supportingContent = supporting?.let { { Text(it) } },
        leadingContent = {
            AppIcon(app.packageName, icons, size = 40.dp)
        },
        trailingContent = { Switch(checked = checked, onCheckedChange = onCheckedChange) }
    )
}
