package com.karuhundeveloper.teddyguard.ui

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.karuhundeveloper.teddyguard.R
import com.karuhundeveloper.teddyguard.core.Prefs
import com.karuhundeveloper.teddyguard.core.QueryLog
import com.karuhundeveloper.teddyguard.core.RuntimeState
import com.karuhundeveloper.teddyguard.filter.AllowlistStore
import com.karuhundeveloper.teddyguard.filter.BlocklistRepository
import com.karuhundeveloper.teddyguard.ui.theme.TeddyTheme
import com.karuhundeveloper.teddyguard.util.formatNumber
import com.karuhundeveloper.teddyguard.vpn.TeddyGuardVpnService
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class RootScreen {
    Home,
    Log,
}

private const val ACTION_PRIVATE_DNS_SETTINGS = "android.settings.PRIVATE_DNS_SETTINGS"
private const val REPO_URL = "https://github.com/bayurifkialghifari/teddyguard"

@Composable
fun TeddyGuardRoot(onToggle: (Boolean) -> Unit) {
    val palette = TeddyTheme.palette
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val running by RuntimeState.running.collectAsStateWithLifecycle()
    val starting by RuntimeState.starting.collectAsStateWithLifecycle()
    val blockedToday by RuntimeState.blockedToday.collectAsStateWithLifecycle()
    val queriesToday by RuntimeState.queriesToday.collectAsStateWithLifecycle()
    val filterRules by RuntimeState.filterRules.collectAsStateWithLifecycle()
    val filtersUpdatedAt by RuntimeState.filtersUpdatedAt.collectAsStateWithLifecycle()
    val privateDnsStrict by RuntimeState.privateDnsStrict.collectAsStateWithLifecycle()
    val updatingFilters by BlocklistRepository.updating.collectAsStateWithLifecycle()
    val allowlist by AllowlistStore.domains.collectAsStateWithLifecycle()

    var excluded by remember { mutableStateOf(Prefs.excludedApps(context)) }
    val restartJob = remember { mutableStateOf<Job?>(null) }

    var screen by rememberSaveable { mutableStateOf(RootScreen.Home) }
    var showMenu by rememberSaveable { mutableStateOf(false) }
    var showHelp by rememberSaveable { mutableStateOf(false) }
    var showExcluded by rememberSaveable { mutableStateOf(false) }
    var showAllowed by rememberSaveable { mutableStateOf(false) }
    var showClearDialog by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        RuntimeState.errors.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val allowDomain: (String) -> Unit = { host ->
        if (AllowlistStore.add(context, host)) {
            scope.launch {
                snackbarHostState.showSnackbar(
                    context.getString(R.string.log_allowed_message, host),
                )
            }
        }
    }

    val runUpdate: () -> Unit = {
        if (!BlocklistRepository.updating.value) {
            scope.launch {
                val result = BlocklistRepository.update(context.applicationContext)
                val message = result.fold(
                    onSuccess = {
                        context.getString(R.string.update_success, formatNumber(it.toLong()))
                    },
                    onFailure = {
                        context.getString(R.string.update_failed)
                    },
                )
                snackbarHostState.showSnackbar(message)
            }
        }
    }

    val openPrivateDns: () -> Unit = {
        val action = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            ACTION_PRIVATE_DNS_SETTINGS
        } else {
            Settings.ACTION_WIRELESS_SETTINGS
        }
        val opened = runCatching { context.startActivity(Intent(action)) }.isSuccess
        if (!opened) {
            runCatching { context.startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS)) }
        }
    }

    val openGitHub: () -> Unit = {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(REPO_URL)))
        }
    }

    val toggleExcluded: (String, Boolean) -> Unit = { packageName, enabled ->
        val updated = if (enabled) excluded + packageName else excluded - packageName
        excluded = updated
        Prefs.setExcludedApps(context, updated)
        if (running) {
            scope.launch {
                snackbarHostState.showSnackbar(context.getString(R.string.excluded_restarting))
            }
            restartJob.value?.cancel()
            restartJob.value = scope.launch {
                delay(700)
                runCatching { TeddyGuardVpnService.restart(context) }
            }
        }
    }

    BackHandler(enabled = screen == RootScreen.Log) {
        screen = RootScreen.Home
    }

    Scaffold(
        containerColor = palette.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            when (screen) {
                RootScreen.Home -> HomeScreen(
                    running = running,
                    starting = starting,
                    blockedToday = blockedToday,
                    filterRules = filterRules,
                    updatingFilters = updatingFilters,
                    privateDnsStrict = privateDnsStrict,
                    onToggle = onToggle,
                    onOpenLog = { screen = RootScreen.Log },
                    onOpenMenu = { showMenu = true },
                    onOpenHelp = { showHelp = true },
                    onOpenGitHub = openGitHub,
                    onOpenPrivateDns = openPrivateDns,
                )

                RootScreen.Log -> LogScreen(
                    blockedToday = blockedToday,
                    queriesToday = queriesToday,
                    allowlist = allowlist,
                    onBack = { screen = RootScreen.Home },
                    onAllow = allowDomain,
                    onRequestClear = { showClearDialog = true },
                )
            }
        }
    }

    if (showMenu) {
        MenuSheet(
            filtersUpdatedAt = filtersUpdatedAt,
            updatingFilters = updatingFilters,
            onDismiss = { showMenu = false },
            onOpenLog = {
                showMenu = false
                screen = RootScreen.Log
            },
            onOpenExcluded = {
                showMenu = false
                showExcluded = true
            },
            onOpenAllowed = {
                showMenu = false
                showAllowed = true
            },
            onUpdateFilters = {
                showMenu = false
                runUpdate()
            },
            onOpenHelp = {
                showMenu = false
                showHelp = true
            },
        )
    }

    if (showHelp) {
        HelpSheet(onDismiss = { showHelp = false })
    }

    if (showExcluded) {
        ExcludedAppsSheet(
            excluded = excluded,
            onToggle = toggleExcluded,
            onDismiss = { showExcluded = false },
        )
    }

    if (showAllowed) {
        AllowedDomainsSheet(
            domains = allowlist,
            onDismiss = { showAllowed = false },
        )
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            containerColor = palette.surface,
            titleContentColor = palette.text,
            textContentColor = palette.muted,
            title = { Text(stringResource(R.string.log_clear_title)) },
            text = { Text(stringResource(R.string.log_clear_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        QueryLog.clear()
                        showClearDialog = false
                    },
                ) {
                    Text(
                        text = stringResource(R.string.log_clear_confirm),
                        color = palette.accent,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text(
                        text = stringResource(R.string.cancel),
                        color = palette.muted,
                    )
                }
            },
        )
    }
}
