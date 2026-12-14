package com.karuhundeveloper.teddyguard.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.karuhundeveloper.teddyguard.R
import com.karuhundeveloper.teddyguard.ui.theme.TeddyTheme
import com.karuhundeveloper.teddyguard.util.formatNumber

@Composable
fun HomeScreen(
    running: Boolean,
    starting: Boolean,
    blockedToday: Long,
    filterRules: Int,
    updatingFilters: Boolean,
    privateDnsStrict: Boolean,
    onToggle: (Boolean) -> Unit,
    onOpenLog: () -> Unit,
    onOpenMenu: () -> Unit,
    onOpenHelp: () -> Unit,
    onOpenGitHub: () -> Unit,
    onOpenPrivateDns: () -> Unit,
) {
    val palette = TeddyTheme.palette
    val active = running || starting

    val status = when {
        starting -> stringResource(R.string.status_connecting)
        running -> stringResource(R.string.status_protected)
        else -> stringResource(R.string.status_off)
    }
    val description = when {
        starting -> stringResource(R.string.desc_connecting)
        running -> stringResource(R.string.desc_on)
        else -> stringResource(R.string.desc_off)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        HomeTopBar(
            onOpenHelp = onOpenHelp,
            onOpenMenu = onOpenMenu,
            onOpenGitHub = onOpenGitHub,
        )

        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val compact = maxHeight < 560.dp
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (compact) {
                            Modifier.verticalScroll(rememberScrollState())
                        } else {
                            Modifier
                        },
                    )
                    .padding(horizontal = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = if (compact) Arrangement.Top else Arrangement.Center,
            ) {
                if (compact) Spacer(modifier = Modifier.height(24.dp))

                TeddyMark(
                    active = running,
                    modifier = Modifier.size(108.dp),
                )

                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.displaySmall,
                    color = palette.text,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.brand_tagline),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 2.sp,
                    ),
                    color = palette.muted,
                )

                Spacer(modifier = Modifier.height(42.dp))
                TeddyToggle(
                    checked = active,
                    enabled = !starting,
                    starting = starting,
                    onCheckedChange = onToggle,
                )

                Spacer(modifier = Modifier.height(24.dp))
                Text(
                    text = status,
                    style = MaterialTheme.typography.titleLarge,
                    color = if (running) palette.accent else palette.muted,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.muted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(max = 300.dp),
                )

                if (privateDnsStrict) {
                    Spacer(modifier = Modifier.height(20.dp))
                    PrivateDnsBanner(onOpen = onOpenPrivateDns)
                }

                if (compact) Spacer(modifier = Modifier.height(24.dp))
            }
        }

        StatsCard(
            blockedToday = blockedToday,
            filterRules = filterRules,
            updatingFilters = updatingFilters,
            onOpenLog = onOpenLog,
        )
    }
}

@Composable
private fun HomeTopBar(
    onOpenHelp: () -> Unit,
    onOpenMenu: () -> Unit,
    onOpenGitHub: () -> Unit,
) {
    val palette = TeddyTheme.palette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 6.dp, top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TeddyMark(active = false, modifier = Modifier.size(26.dp))
        Spacer(modifier = Modifier.size(8.dp))
        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.titleMedium,
            color = palette.text,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(modifier = Modifier.weight(1f))
        IconButton(onClick = onOpenGitHub) {
            Icon(
                painter = painterResource(R.drawable.ic_github),
                contentDescription = stringResource(R.string.github),
                tint = palette.text,
            )
        }
        IconButton(onClick = onOpenHelp) {
            Icon(
                imageVector = Icons.Outlined.Info,
                contentDescription = stringResource(R.string.help),
                tint = palette.text,
            )
        }
        IconButton(onClick = onOpenMenu) {
            Icon(
                imageVector = Icons.Rounded.Menu,
                contentDescription = stringResource(R.string.menu),
                tint = palette.text,
            )
        }
    }
}

@Composable
private fun StatsCard(
    blockedToday: Long,
    filterRules: Int,
    updatingFilters: Boolean,
    onOpenLog: () -> Unit,
) {
    val palette = TeddyTheme.palette
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 16.dp),
        shape = RoundedCornerShape(26.dp),
        color = palette.surface,
        shadowElevation = 1.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.blocked_today),
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.muted,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = formatNumber(blockedToday),
                    style = MaterialTheme.typography.displaySmall.copy(fontSize = 32.sp),
                    color = palette.text,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (updatingFilters) {
                        stringResource(R.string.updating_filters)
                    } else {
                        stringResource(R.string.domains_count, formatNumber(filterRules.toLong()))
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.muted,
                )
            }

            Button(
                onClick = onOpenLog,
                shape = RoundedCornerShape(22.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.onAccent,
                ),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
            ) {
                Text(
                    text = stringResource(R.string.view_log),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
private fun PrivateDnsBanner(onOpen: () -> Unit) {
    val palette = TeddyTheme.palette
    Surface(
        modifier = Modifier.widthIn(max = 360.dp),
        shape = RoundedCornerShape(18.dp),
        color = palette.warningBackground,
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Outlined.WarningAmber,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = palette.warningText,
            )
            Spacer(modifier = Modifier.size(8.dp))
            Text(
                text = stringResource(R.string.private_dns_warning),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.labelSmall,
                color = palette.warningText,
            )
            TextButton(
                onClick = onOpen,
                colors = ButtonDefaults.textButtonColors(contentColor = palette.warningText),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    text = stringResource(R.string.private_dns_open),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                )
            }
        }
    }
}
