package com.fibelatti.photowidget.platform

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.os.UserManagerCompat
import java.util.concurrent.atomic.AtomicBoolean
import timber.log.Timber

/**
 * Runs [block] immediately if the user is unlocked, or else once [Intent.ACTION_USER_UNLOCKED] is
 * received.
 *
 * While the device boots, the process can start after credential encrypted storage becomes
 * available but before the system reports the user as unlocked. WorkManager refuses to initialize
 * in that window and crashes the process, so code that can touch it during that window goes
 * through here. The check matches the one WorkManager makes.
 *
 * The broadcast is only delivered to registered receivers, so the receiver lives as long as the
 * process does or until the user is unlocked, whichever comes first.
 */
fun Context.doWhenUserUnlocked(block: (Context) -> Unit) {
    val appContext: Context = applicationContext

    if (UserManagerCompat.isUserUnlocked(appContext)) {
        block(appContext)
        return
    }

    Timber.i("User is locked, deferring until unlocked")

    val completed = AtomicBoolean(false)
    val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == Intent.ACTION_USER_UNLOCKED) {
                complete(appContext, receiver = this, completed = completed, block = block)
            }
        }
    }

    appContext.registerReceiver(receiver, IntentFilter(Intent.ACTION_USER_UNLOCKED))

    // The user might have been unlocked between the first check and the registration, in which
    // case the broadcast was already sent.
    if (UserManagerCompat.isUserUnlocked(appContext)) {
        complete(appContext, receiver = receiver, completed = completed, block = block)
    }
}

private fun complete(
    context: Context,
    receiver: BroadcastReceiver,
    completed: AtomicBoolean,
    block: (Context) -> Unit,
) {
    if (!completed.compareAndSet(false, true)) return

    Timber.i("User unlocked, resuming deferred work")

    context.unregisterReceiver(receiver)
    block(context)
}
