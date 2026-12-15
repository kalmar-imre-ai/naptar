package com.kalmarimre.naptar

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Újraindítás, frissítés vagy időzóna-váltás után újraütemezi az emlékeztetőket */
class BootReceiver : BroadcastReceiver() {

    /** A rendszeresemény beérkezésekor minden bejegyzés riasztását újra beállítja */
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_TIME_CHANGED ->
                Scheduler.scheduleAll(context, EntryStore.load(context))
        }
    }
}
