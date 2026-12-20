package com.fibelatti.photowidget.configure

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.net.Uri
import com.fibelatti.photowidget.model.PhotoWidget
import com.fibelatti.photowidget.model.PhotoWidgetAspectRatio
import com.fibelatti.photowidget.model.PhotoWidgetCustomAspectRatio
import com.fibelatti.photowidget.model.PhotoWidgetSource
import com.fibelatti.photowidget.platform.intentExtras

var Intent.appWidgetId: Int by intentExtras(
    key = AppWidgetManager.EXTRA_APPWIDGET_ID,
    default = AppWidgetManager.INVALID_APPWIDGET_ID,
)

var Intent.transparent: Boolean by intentExtras(default = false)

var Intent.duplicateFromId: Int? by intentExtras()

var Intent.restoreFromId: Int? by intentExtras()

var Intent.aspectRatio: PhotoWidgetAspectRatio by intentExtras()

var Intent.customAspectRatio: PhotoWidgetCustomAspectRatio? by intentExtras()

var Intent.widgetSource: PhotoWidgetSource by intentExtras()

var Intent.sharedPhotos: List<Uri>? by intentExtras()

var Intent.backupWidget: PhotoWidget? by intentExtras()
