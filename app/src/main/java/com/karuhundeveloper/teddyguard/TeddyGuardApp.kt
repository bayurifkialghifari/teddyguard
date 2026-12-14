package com.karuhundeveloper.teddyguard

import android.app.Application
import com.karuhundeveloper.teddyguard.core.Stats
import com.karuhundeveloper.teddyguard.filter.AllowlistStore
import com.karuhundeveloper.teddyguard.filter.BlocklistRepository
import com.karuhundeveloper.teddyguard.util.Notifications

class TeddyGuardApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Stats.attach(this)
        AllowlistStore.load(this)
        Notifications.ensureChannel(this)
        BlocklistRepository.ensureLoadedAsync(this)
    }
}
