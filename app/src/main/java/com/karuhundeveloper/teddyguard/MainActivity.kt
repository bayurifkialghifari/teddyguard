package com.karuhundeveloper.teddyguard

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.karuhundeveloper.teddyguard.core.RuntimeState
import com.karuhundeveloper.teddyguard.ui.TeddyGuardRoot
import com.karuhundeveloper.teddyguard.ui.theme.TeddyGuardTheme
import com.karuhundeveloper.teddyguard.util.PrivateDns
import com.karuhundeveloper.teddyguard.vpn.TeddyGuardVpnService

class MainActivity : ComponentActivity() {

    private var pendingEnable = false

    private val consentLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            TeddyGuardVpnService.start(this)
        } else {
            RuntimeState.error(getString(R.string.error_vpn_permission))
        }
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        prepareAndStart()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TeddyGuardTheme {
                TeddyGuardRoot(onToggle = ::setEnabled)
            }
        }
        handleAutoStart(intent)
    }

    override fun onResume() {
        super.onResume()
        RuntimeState.privateDnsStrict.value = PrivateDns.isStrict(this)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleAutoStart(intent)
    }

    private fun handleAutoStart(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_AUTO_START, false) == true) {
            intent.removeExtra(EXTRA_AUTO_START)
            setEnabled(true)
        }
    }

    private fun setEnabled(enabled: Boolean) {
        if (!enabled) {
            TeddyGuardVpnService.stop(this)
            return
        }
        if (RuntimeState.running.value || RuntimeState.starting.value) return

        pendingEnable = true
        val needsNotificationPermission =
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.POST_NOTIFICATIONS,
                ) != PackageManager.PERMISSION_GRANTED

        if (needsNotificationPermission) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            prepareAndStart()
        }
    }

    private fun prepareAndStart() {
        if (!pendingEnable) return
        pendingEnable = false
        val consent = VpnService.prepare(this)
        if (consent != null) {
            consentLauncher.launch(consent)
        } else {
            TeddyGuardVpnService.start(this)
        }
    }

    companion object {
        const val EXTRA_AUTO_START = "com.karuhundeveloper.teddyguard.extra.AUTO_START"
    }
}
