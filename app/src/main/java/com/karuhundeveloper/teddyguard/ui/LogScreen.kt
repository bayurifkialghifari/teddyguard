package com.karuhundeveloper.teddyguard.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.karuhundeveloper.teddyguard.R
import com.karuhundeveloper.teddyguard.core.QueryEntry
import com.karuhundeveloper.teddyguard.core.QueryLog
import com.karuhundeveloper.teddyguard.filter.AllowlistStore
import com.karuhundeveloper.teddyguard.ui.theme.TeddyTheme
import com.karuhundeveloper.teddyguard.util.formatLogTime
import com.karuhundeveloper.teddyguard.util.formatNumber
import com.karuhundeveloper.teddyguard.util.formatQueryType

private enum class LogFilter {
    Blocked,
    Allowed,
    All,
}

@Composable
fun LogScreen(
    blockedToday: Long,
    queriesToday: Long,
    allowlist: Set<String>,
    onBack: () -> Unit,
    onAllow: (String) -> Unit,
    onRequestClear: () -> Unit,
) {
    val palette = TeddyTheme.palette
    val entries by QueryLog.entriesFlow.collectAsStateWithLifecycle()
    var filter by rememberSaveable { mutableStateOf(LogFilter.Blocked) }

    LaunchedEffect(Unit) {
        QueryLog.refresh()
    }

    val filtered = remember(entries, filter) {
        when (filter) {
            LogFilter.Blocked -> entries.filter { it.blocked }
            LogFilter.Allowed -> entries.filter { !it.blocked }
            LogFilter.All -> entries
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 6.dp, end = 6.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.back),
                    tint = palette.text,
                )
            }
            Text(
                text = stringResource(R.string.log_title),
                style = MaterialTheme.typography.headlineSmall,
                color = palette.text,
            )
            Spacer(modifier = Modifier.weight(1f))
            IconButton(onClick = onRequestClear) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = stringResource(R.string.log_clear),
                    tint = palette.muted,
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(top = 6.dp, bottom = 10.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.blocked_today),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.muted,
                )
                Text(
                    text = formatNumber(blockedToday),
                    style = MaterialTheme.typography.headlineSmall,
                    color = palette.accent,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = stringResource(R.string.queries_today),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.muted,
                )
                Text(
                    text = formatNumber(queriesToday),
                    style = MaterialTheme.typography.headlineSmall,
                    color = palette.text,
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LogFilterChip(
                selected = filter == LogFilter.Blocked,
                label = stringResource(R.string.log_filter_blocked),
                onClick = { filter = LogFilter.Blocked },
            )
            LogFilterChip(
                selected = filter == LogFilter.Allowed,
                label = stringResource(R.string.log_filter_allowed),
                onClick = { filter = LogFilter.Allowed },
            )
            LogFilterChip(
                selected = filter == LogFilter.All,
                label = stringResource(R.string.log_filter_all),
                onClick = { filter = LogFilter.All },
            )
        }

        if (filtered.isEmpty()) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                TeddyMark(active = false, modifier = Modifier.size(56.dp))
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.log_empty_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.text,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.log_empty_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.muted,
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
            ) {
                items(filtered, key = { it.id }) { entry ->
                    LogRow(
                        entry = entry,
                        allowlist = allowlist,
                        onAllow = onAllow,
                    )
                }
                item {
                    Text(
                        text = stringResource(R.string.log_footer),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 16.dp, bottom = 24.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.muted,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
private fun LogFilterChip(
    selected: Boolean,
    label: String,
    onClick: () -> Unit,
) {
    val palette = TeddyTheme.palette
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        colors = FilterChipDefaults.filterChipColors(
            containerColor = palette.surface,
            labelColor = palette.muted,
            selectedContainerColor = palette.accent,
            selectedLabelColor = palette.onAccent,
        ),
    )
}

@Composable
private fun LogRow(
    entry: QueryEntry,
    allowlist: Set<String>,
    onAllow: (String) -> Unit,
) {
    val palette = TeddyTheme.palette
    val isAllowed = AllowlistStore.matches(entry.host, allowlist)

    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(
                        if (entry.blocked) palette.accent else palette.muted.copy(alpha = 0.4f),
                    ),
            )
            Spacer(modifier = Modifier.size(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.host,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = palette.text,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row {
                    Text(
                        text = formatLogTime(entry.timestamp),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.muted,
                    )
                    Text(
                        text = "  ·  ${formatQueryType(entry.qType)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.muted,
                    )
                    if (!entry.blocked) {
                        Text(
                            text = "  ·  ${stringResource(R.string.log_filter_allowed)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.success,
                        )
                    }
                }
            }

            when {
                entry.blocked && !isAllowed -> {
                    TextButton(
                        onClick = { onAllow(entry.host) },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.log_allow),
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.accent,
                        )
                    }
                }

                entry.blocked -> {
                    Text(
                        text = stringResource(R.string.log_filter_allowed),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.success,
                    )
                }
            }
        }
        HorizontalDivider(color = palette.divider)
    }
}
