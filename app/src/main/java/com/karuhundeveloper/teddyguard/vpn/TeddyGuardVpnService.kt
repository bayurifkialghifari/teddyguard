package com.karuhundeveloper.teddyguard.vpn

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.VpnService
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.karuhundeveloper.teddyguard.MainActivity
import com.karuhundeveloper.teddyguard.R
import com.karuhundeveloper.teddyguard.core.Prefs
import com.karuhundeveloper.teddyguard.core.QueryLog
import com.karuhundeveloper.teddyguard.core.RuntimeState
import com.karuhundeveloper.teddyguard.core.Stats
import com.karuhundeveloper.teddyguard.filter.BlocklistRepository
import com.karuhundeveloper.teddyguard.util.Notifications
import com.karuhundeveloper.teddyguard.util.formatNumber
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.Executors
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

/**
 * A DNS-only VPN. Only the configured resolver addresses are routed into the
 * tunnel, so normal traffic keeps using the regular network path.
 */
class TeddyGuardVpnService : VpnService() {

    private val vpnLock = Any()
    private val writeLock = Any()
    private val mainHandler = Handler(Looper.getMainLooper())
    private val connectExecutor = Executors.newSingleThreadExecutor()
    private val packetExecutor = ThreadPoolExecutor(
        2,
        8,
        30L,
        TimeUnit.SECONDS,
        LinkedBlockingQueue(256),
        ThreadPoolExecutor.DiscardOldestPolicy(),
    )

    @Volatile
    private var running = false

    private var tunnel: ParcelFileDescriptor? = null
    private var tunnelInput: FileInputStream? = null
    private var tunnelOutput: FileOutputStream? = null
    private var readerThread: Thread? = null
    private var lastNotificationCount = -1L

    private val resolver by lazy { DohResolver { socket -> protect(socket) } }

    private val notificationTicker = object : Runnable {
        override fun run() {
            if (!running) return
            updateNotification()
            mainHandler.postDelayed(this, NOTIFICATION_REFRESH_MS)
        }
    }

    override fun onCreate() {
        super.onCreate()
        Notifications.ensureChannel(this)
        Stats.attach(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                // The service may be started only to deliver this action. Call
                // startForeground first so startForegroundService() cannot time
                // out; if it is already foreground this is a no-op update.
                startForegroundCompat()
                shutdown()
                return START_NOT_STICKY
            }

            ACTION_RESTART -> {
                startForegroundCompat()
                restartVpn()
                return START_STICKY
            }
        }

        startForegroundCompat()
        startVpn()
        return START_STICKY
    }

    override fun onRevoke() {
        RuntimeState.error(getString(R.string.error_vpn_revoked))
        synchronized(vpnLock) { teardownLocked() }
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
        super.onRevoke()
    }

    override fun onDestroy() {
        synchronized(vpnLock) { teardownLocked() }
        mainHandler.removeCallbacksAndMessages(null)
        packetExecutor.shutdownNow()
        connectExecutor.shutdownNow()
        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
        Stats.flush()
        super.onDestroy()
    }

    private fun startVpn() {
        connectExecutor.execute {
            synchronized(vpnLock) {
                if (!running) establishLocked()
            }
        }
    }

    private fun restartVpn() {
        connectExecutor.execute {
            synchronized(vpnLock) {
                teardownLocked()
                try {
                    Thread.sleep(150)
                } catch (_: InterruptedException) {
                    return@synchronized
                }
                establishLocked()
            }
        }
    }

    private fun establishLocked() {
        if (running) return
        RuntimeState.starting.value = true

        try {
            BlocklistRepository.ensureLoadedBlocking(applicationContext)

            val builder = Builder()
                .setSession(getString(R.string.app_name))
                .setMtu(MTU)
                .addAddress(VPN_ADDRESS, VPN_PREFIX)
                .addDnsServer(VPN_DNS)
                .addRoute(VPN_DNS, 32)
                .setBlocking(true)

            for (address in PUBLIC_DNS_SERVERS) {
                builder.addRoute(address, 32)
            }

            // Routing all traffic is deliberately avoided. This keeps power use
            // and throughput close to a normal connection.
            try {
                builder.addDisallowedApplication(packageName)
            } catch (_: Exception) {
            }
            for (excluded in Prefs.excludedApps(this)) {
                try {
                    builder.addDisallowedApplication(excluded)
                } catch (_: Exception) {
                }
            }

            val descriptor = builder.establish()
                ?: throw IllegalStateException("The VPN could not be established")

            tunnel = descriptor
            tunnelOutput = FileOutputStream(descriptor.fileDescriptor)
            running = true
            RuntimeState.running.value = true
            RuntimeState.starting.value = false
            lastNotificationCount = -1L
            updateNotification()

            mainHandler.removeCallbacks(notificationTicker)
            mainHandler.postDelayed(notificationTicker, NOTIFICATION_REFRESH_MS)

            readerThread = Thread({ readLoop(descriptor) }, "teddyguard-tun").also { it.start() }
        } catch (_: Throwable) {
            teardownLocked()
            RuntimeState.starting.value = false
            RuntimeState.error(getString(R.string.error_vpn_start))
            mainHandler.post { stopSelf() }
        }
    }

    private fun teardownLocked() {
        running = false
        RuntimeState.running.value = false
        RuntimeState.starting.value = false
        mainHandler.removeCallbacks(notificationTicker)

        runCatching { tunnelOutput?.close() }
        runCatching { tunnelInput?.close() }
        runCatching { tunnel?.close() }
        tunnel = null
        tunnelInput = null
        tunnelOutput = null
        readerThread = null

        Stats.flush()
    }

    private fun readLoop(descriptor: ParcelFileDescriptor) {
        try {
            FileInputStream(descriptor.fileDescriptor).use { input ->
                tunnelInput = input
                val buffer = ByteArray(32767)
                while (running) {
                    val length = try {
                        input.read(buffer)
                    } catch (_: IOException) {
                        break
                    }
                    if (length <= 0) continue

                    val query = DnsPacket.parseQuery(buffer, length) ?: continue
                    try {
                        packetExecutor.execute { handleQuery(query) }
                    } catch (_: RejectedExecutionException) {
                    }
                }
            }
        } catch (_: Exception) {
        } finally {
            if (running) {
                running = false
                RuntimeState.running.value = false
                Stats.flush()
                mainHandler.post { stopSelf() }
            }
        }
    }

    private fun handleQuery(query: ParsedQuery) {
        val message = query.message
        val blocked = BlocklistRepository.isBlocked(message.host)

        Stats.record(blocked)
        QueryLog.record(message.host, message.qType, blocked)

        val dnsResponse = if (blocked) {
            DnsPacket.buildErrorResponse(message, DnsPacket.RCODE_NXDOMAIN)
        } else {
            resolver.resolve(message)
                ?: DnsPacket.buildErrorResponse(message, DnsPacket.RCODE_SERVFAIL)
        }

        if (dnsResponse.isNotEmpty()) {
            writePacket(DnsPacket.buildUdpResponse(query, dnsResponse))
        }
    }

    private fun writePacket(packet: ByteArray) {
        if (!running || packet.isEmpty()) return
        val output = tunnelOutput ?: return
        try {
            synchronized(writeLock) {
                output.write(packet)
            }
        } catch (_: IOException) {
        }
    }

    private fun startForegroundCompat() {
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun updateNotification() {
        val count = RuntimeState.blockedToday.value
        if (count == lastNotificationCount) return
        lastNotificationCount = count
        runCatching {
            NotificationManagerCompat.from(this).notify(NOTIFICATION_ID, buildNotification())
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val openPendingIntent = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val stopIntent = Intent(this, TeddyGuardVpnService::class.java).setAction(ACTION_STOP)
        val stopPendingIntent = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        return NotificationCompat.Builder(this, Notifications.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(getString(R.string.notification_title))
            .setContentText(
                getString(
                    R.string.notification_text,
                    formatNumber(RuntimeState.blockedToday.value),
                ),
            )
            .setContentIntent(openPendingIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(0, getString(R.string.notification_stop), stopPendingIntent)
            .build()
    }

    private fun shutdown() {
        synchronized(vpnLock) { teardownLocked() }
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    companion object {
        private const val VPN_ADDRESS = "10.111.222.1"
        private const val VPN_DNS = "10.111.222.2"
        private const val VPN_PREFIX = 24
        private const val MTU = 4096
        private const val NOTIFICATION_ID = 21
        private const val NOTIFICATION_REFRESH_MS = 3000L
        private const val ACTION_STOP = "com.karuhundeveloper.teddyguard.action.STOP"
        private const val ACTION_RESTART = "com.karuhundeveloper.teddyguard.action.RESTART"

        private val PUBLIC_DNS_SERVERS = listOf(
            "8.8.8.8",
            "8.8.4.4",
            "1.1.1.1",
            "1.0.0.1",
            "9.9.9.9",
            "149.112.112.112",
            "208.67.222.222",
            "208.67.220.220",
        )

        fun start(context: Context) {
            val intent = Intent(context, TeddyGuardVpnService::class.java)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            // Some OEM builds ignore stopService() while a VPN is active. Send
            // the same explicit ACTION_STOP used by the notification, and keep
            // stopService() as a fallback for background restrictions.
            val stopIntent = Intent(context, TeddyGuardVpnService::class.java)
                .setAction(ACTION_STOP)
            val sent = runCatching {
                ContextCompat.startForegroundService(context, stopIntent)
            }.isSuccess
            if (!sent) {
                runCatching {
                    context.stopService(Intent(context, TeddyGuardVpnService::class.java))
                }
            }
        }

        fun restart(context: Context) {
            val intent = Intent(context, TeddyGuardVpnService::class.java)
                .setAction(ACTION_RESTART)
            ContextCompat.startForegroundService(context, intent)
        }
    }
}
