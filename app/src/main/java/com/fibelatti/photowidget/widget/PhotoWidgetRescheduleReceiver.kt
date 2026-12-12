package com.fibelatti.photowidget.widget

import android.content.Context
import android.content.Intent
import com.fibelatti.photowidget.di.PhotoWidgetEntryPoint
import com.fibelatti.photowidget.platform.EntryPointBroadcastReceiver
import com.fibelatti.photowidget.platform.doWhenUserUnlocked
import timber.log.Timber

class PhotoWidgetRescheduleReceiver : EntryPointBroadcastReceiver() {

    override suspend fun doWork(context: Context, intent: Intent, entryPoint: PhotoWidgetEntryPoint) {
        Timber.i("Working...")

        val isBoot: Boolean = intent.action == Intent.ACTION_BOOT_COMPLETED ||
            intent.action == Intent.ACTION_LOCKED_BOOT_COMPLETED
        val isUpdate: Boolean = intent.action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            (intent.action == Intent.ACTION_PACKAGE_REPLACED && intent.data?.schemeSpecificPart == context.packageName)
        val isManual: Boolean = ACTION_RESCHEDULE == intent.action

        if (isBoot || isUpdate || isManual) {
            context.doWhenUserUnlocked { unlockedContext ->
                PhotoWidgetRescheduleWorker.enqueueWork(context = unlockedContext)
                PhotoWidgetSyncWorker.enqueueWork(context = unlockedContext)
            }
        }
    }

    companion object {

        private const val ACTION_RESCHEDULE = "com.fibelatti.photowidget.action.RESCHEDULE"

        fun intent(context: Context): Intent = Intent(ACTION_RESCHEDULE).apply {
            setClassName(context.packageName, "com.fibelatti.photowidget.widget.PhotoWidgetRescheduleReceiver")
        }
    }
}
