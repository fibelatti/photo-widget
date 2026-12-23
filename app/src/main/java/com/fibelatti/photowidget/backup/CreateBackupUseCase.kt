package com.fibelatti.photowidget.backup

import android.content.Context
import com.fibelatti.photowidget.model.PhotoWidget
import com.fibelatti.photowidget.model.PhotoWidgetSource
import com.fibelatti.photowidget.widget.LoadPhotoWidgetUseCase
import com.fibelatti.photowidget.widget.data.PhotoWidgetStorage
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import timber.log.Timber

class CreateBackupUseCase @Inject constructor(
    @ApplicationContext private val context: Context,
    private val photoWidgetStorage: PhotoWidgetStorage,
    private val loadPhotoWidgetUseCase: LoadPhotoWidgetUseCase,
    private val json: Json,
    private val zipUtils: ZipUtils,
) {

    /**
     * @return the backup file, or `null` when there are no widgets to export
     */
    suspend operator fun invoke(): File? = withContext(Dispatchers.IO) {
        Timber.i("Creating backup. Loading widgets...")

        val widgetsToExport: Map<Int, PhotoWidget> = photoWidgetStorage.getKnownWidgetIds()
            .first()
            .associateWith { id: Int -> loadPhotoWidgetUseCase(appWidgetId = id).first() }
            .filterValues(PhotoWidget::supportsBackup)

        val backupDir: File = createBackupFiles()

        val zipFile: File = try {
            val exportedWidgets: Map<Int, PhotoWidget> = exportPhotos(backupDir = backupDir, widgets = widgetsToExport)

            if (exportedWidgets.isEmpty()) {
                Timber.i("No widgets to export. Skipping backup.")
                return@withContext null
            }

            exportData(backupDir = backupDir, widgets = exportedWidgets)

            zipUtils.writeToZip(sourceDir = backupDir, destinationDir = context.cacheDir)
        } finally {
            backupDir.deleteRecursively()
        }

        Timber.i("Backup file created successfully!")

        return@withContext zipFile
    }

    private fun createBackupFiles(): File {
        Timber.d("Creating backup files...")

        val timestamp: String = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val dirName = "mpw_backup_$timestamp"
        val backupDir: File = File("${context.cacheDir}/$dirName")
            .apply {
                if (exists()) deleteRecursively()
                mkdirs()
            }

        return backupDir
    }

    private fun exportData(backupDir: File, widgets: Map<Int, PhotoWidget>) {
        Timber.d("Populating backup json...")

        val backupJson: File = File("$backupDir/widgets.json")
            .apply { createNewFile() }
        val export: List<PhotoWidgetExport> = widgets.map { (id, photoWidget) ->
            photoWidget.toPhotoWidgetExport(id = id)
        }

        backupJson.writeText(text = json.encodeToString(export))
    }

    /**
     * @return the widgets that had photos to export
     */
    private suspend fun exportPhotos(backupDir: File, widgets: Map<Int, PhotoWidget>): Map<Int, PhotoWidget> {
        Timber.d("Copying photo files...")

        return widgets.filterKeys { widgetId: Int ->
            currentCoroutineContext().ensureActive()
            photoWidgetStorage.exportWidgetDir(appWidgetId = widgetId, destinationDir = backupDir)
        }
    }
}

private val PhotoWidget.supportsBackup: Boolean
    get() = (source == PhotoWidgetSource.PHOTOS || source == PhotoWidgetSource.GIF) &&
        !transparent
