package com.fibelatti.photowidget.widget

import android.Manifest
import android.app.UiAutomation
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.ContentProvider
import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ProviderInfo
import android.database.Cursor
import android.database.MatrixCursor
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import androidx.core.graphics.createBitmap
import androidx.core.graphics.get
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import coil3.ImageLoader
import coil3.request.allowHardware
import com.fibelatti.photowidget.di.PhotoWidgetEntryPoint
import com.fibelatti.photowidget.di.entryPoint
import com.fibelatti.photowidget.model.LocalPhoto
import com.fibelatti.photowidget.model.PhotoWidget
import com.fibelatti.photowidget.model.PhotoWidgetAspectRatio
import com.fibelatti.photowidget.model.PhotoWidgetCustomAspectRatio
import com.fibelatti.photowidget.model.PreparedCurrentPhoto
import com.fibelatti.photowidget.platform.ImageFormatDetector
import com.fibelatti.photowidget.platform.ImageFormatMatcherFactory
import com.fibelatti.photowidget.platform.PhotoDecoder
import com.fibelatti.photowidget.platform.UriPermissionGrantor
import com.fibelatti.photowidget.tooling.targetContext
import com.fibelatti.photowidget.widget.data.PhotoWidgetDatabase
import com.fibelatti.photowidget.widget.data.PhotoWidgetExternalFileStorage
import com.fibelatti.photowidget.widget.data.PhotoWidgetInternalFileStorage
import com.fibelatti.photowidget.widget.data.WidgetDirectoryDto
import com.google.common.truth.Truth.assertThat
import java.io.File
import java.util.UUID
import kotlin.math.roundToInt
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test

class PrepareCurrentPhotoUseCaseTests {

    private val directoryName: String = "test-${UUID.randomUUID()}"
    private val photoFile: File = File.createTempFile("prepare-current-photo", ".png", targetContext.cacheDir)

    private val imageLoader: ImageLoader = ImageLoader.Builder(targetContext).allowHardware(enable = false).build()
    private val database: PhotoWidgetDatabase = Room.inMemoryDatabaseBuilder(
        context = targetContext,
        klass = PhotoWidgetDatabase::class.java,
    ).build()

    private val appWidgetHost = AppWidgetHost(targetContext, HOST_ID)
    private val appWidgetId: Int = appWidgetHost.allocateAppWidgetId()

    @Before
    fun setup() {
        bindWidget()
        runBlocking {
            database.widgetDirectoryDao().insert(
                WidgetDirectoryDto(directoryName = directoryName, widgetId = appWidgetId),
            )
        }
    }

    @After
    fun tearDown() {
        appWidgetHost.deleteAppWidgetId(appWidgetId)
        database.close()
        imageLoader.shutdown()
        photoFile.delete()
        File(targetContext.filesDir, "widgets/current_photos/$directoryName").deleteRecursively()
    }

    @Test
    fun photoCroppedToACustomAspectRatioFillsTheWidget() {
        writePhoto(width = 2000, height = 1200)
        resizeWidget(sizeDp = 200)

        val bitmap: Bitmap = prepareCurrentPhoto(
            photoWidget = photoWidget(
                aspectRatio = PhotoWidgetAspectRatio.CUSTOM,
                customAspectRatio = PhotoWidgetCustomAspectRatio(width = 1, height = 2),
            ),
        ).bitmap

        assertThat(bitmap.height).isEqualTo(dpToPx(200))
        assertThat(bitmap.width).isIn(dpToPx(100)..dpToPx(100) + 1)
    }

    @Test
    fun widgetMadeSmallerIsRenderedAtItsNewSize() {
        writePhoto(width = 2000, height = 1200)

        for (aspectRatio in listOf(PhotoWidgetAspectRatio.SQUARE, PhotoWidgetAspectRatio.ROUNDED_SQUARE)) {
            resizeWidget(sizeDp = 200)
            prepareCurrentPhoto(photoWidget = photoWidget(aspectRatio = aspectRatio))

            resizeWidget(sizeDp = 100)
            val bitmap: Bitmap = prepareCurrentPhoto(photoWidget = photoWidget(aspectRatio = aspectRatio)).bitmap

            assertThat(maxOf(bitmap.width, bitmap.height)).isEqualTo(dpToPx(100))
        }
    }

    @Test
    fun photoThatFillsTheWidgetIsNotLimitedToTheWidgetSize() {
        writePhoto(width = 2000, height = 1200)
        resizeWidget(sizeDp = 100)

        val bitmap: Bitmap = prepareCurrentPhoto(
            photoWidget = photoWidget(aspectRatio = PhotoWidgetAspectRatio.FILL_WIDGET),
        ).bitmap

        assertThat(bitmap.width).isGreaterThan(dpToPx(100))
    }

    @Test
    fun recoveryRendersASmallerPhotoFromAFile() {
        writePhoto(width = 2000, height = 1200)
        val photoWidget: PhotoWidget = photoWidget(aspectRatio = PhotoWidgetAspectRatio.FILL_WIDGET)

        val rejected: PreparedCurrentPhoto = prepareCurrentPhoto(photoWidget = photoWidget)
        val recovered: PreparedCurrentPhoto = prepareCurrentPhoto(photoWidget = photoWidget, recoveryAttempt = 1)

        assertThat(rejected.uri).isNull()
        assertThat(recovered.bitmap.byteCount).isLessThan(rejected.bitmap.byteCount)

        val persisted: Bitmap = targetContext.contentResolver.openInputStream(requireNotNull(recovered.uri))
            .use { stream -> requireNotNull(BitmapFactory.decodeStream(stream)) }

        assertThat(persisted.width to persisted.height)
            .isEqualTo(recovered.bitmap.width to recovered.bitmap.height)
    }

    @Test
    fun crossfadeNeverStartsFromAPhotoThatIsNoLongerOnScreen() {
        writePhoto(width = 100, height = 100)

        val first: PreparedCurrentPhoto = prepareCurrentPhoto(crossfadeIntent = true)
        runBlocking { requireNotNull(first.pendingWrite).invoke() }

        assertThat(prepareCurrentPhoto(crossfadeIntent = true).previousBitmap).isNotNull()

        // Puts a new photo on screen without persisting it, so the persisted one is now outdated.
        prepareCurrentPhoto(crossfadeIntent = false)

        assertThat(prepareCurrentPhoto(crossfadeIntent = true).previousBitmap).isNull()
    }

    @Test
    fun directoryPhotoOverwrittenInPlaceIsRenderedAgain() {
        val provider = FakeDocumentProvider(file = photoFile)
        val useCase: PrepareCurrentPhotoUseCase = createUseCase(context = provider.asContext())
        val photoWidget: PhotoWidget = photoWidget(
            photo = LocalPhoto(photoId = "photo", externalUri = Uri.parse("content://$DOCUMENT_AUTHORITY/photo")),
        )

        writePhoto(width = 100, height = 100, color = Color.RED)
        provider.lastModified = 1
        val original: Bitmap = prepareCurrentPhoto(photoWidget = photoWidget, useCase = useCase).bitmap

        writePhoto(width = 100, height = 100, color = Color.BLUE)
        provider.lastModified = 2
        val overwritten: Bitmap = prepareCurrentPhoto(photoWidget = photoWidget, useCase = useCase).bitmap

        assertThat(original[50, 50]).isEqualTo(Color.RED)
        assertThat(overwritten[50, 50]).isEqualTo(Color.BLUE)
    }

    private fun prepareCurrentPhoto(
        photoWidget: PhotoWidget = photoWidget(),
        crossfadeIntent: Boolean = false,
        recoveryAttempt: Int = 0,
        useCase: PrepareCurrentPhotoUseCase = createUseCase(),
    ): PreparedCurrentPhoto = runBlocking {
        requireNotNull(
            useCase(
                context = targetContext,
                appWidgetId = appWidgetId,
                photoWidget = photoWidget,
                labelTypeface = Typeface.DEFAULT,
                crossfadeIntent = crossfadeIntent,
                recoveryAttempt = recoveryAttempt,
            ),
        )
    }

    private fun createUseCase(context: Context = targetContext): PrepareCurrentPhotoUseCase {
        val decoder = PhotoDecoder(context = context, imageLoader = imageLoader)

        return PrepareCurrentPhotoUseCase(
            decoder = decoder,
            photoWidgetInternalFileStorage = PhotoWidgetInternalFileStorage(
                context = targetContext,
                userPreferencesStorage = entryPoint<PhotoWidgetEntryPoint>(targetContext).userPreferencesStorage(),
                imageFormatDetector = ImageFormatDetector(factory = ImageFormatMatcherFactory()),
                decoder = decoder,
                uriPermissionGrantor = UriPermissionGrantor(context = targetContext),
            ),
            photoWidgetExternalFileStorage = PhotoWidgetExternalFileStorage(context = context),
            widgetDirectoryDao = database.widgetDirectoryDao(),
        )
    }

    private fun photoWidget(
        aspectRatio: PhotoWidgetAspectRatio = PhotoWidgetAspectRatio.ROUNDED_SQUARE,
        customAspectRatio: PhotoWidgetCustomAspectRatio = PhotoWidgetCustomAspectRatio.DEFAULT,
        photo: LocalPhoto = LocalPhoto(photoId = "photo", originalPhotoPath = photoFile.path),
    ): PhotoWidget = PhotoWidget(
        photos = listOf(photo),
        currentPhoto = photo,
        aspectRatio = aspectRatio,
        customAspectRatio = customAspectRatio,
    )

    private fun writePhoto(width: Int, height: Int, color: Int = Color.RED) {
        val photo: Bitmap = createBitmap(width = width, height = height).apply { eraseColor(color) }
        photoFile.outputStream().use { photo.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun bindWidget() {
        val uiAutomation: UiAutomation = InstrumentationRegistry.getInstrumentation().uiAutomation

        uiAutomation.adoptShellPermissionIdentity(Manifest.permission.BIND_APPWIDGET)

        try {
            val isBound: Boolean = AppWidgetManager.getInstance(targetContext).bindAppWidgetIdIfAllowed(
                /* appWidgetId = */ appWidgetId,
                /* provider = */ ComponentName(targetContext, PhotoWidgetProvider::class.java),
            )
            check(isBound) { "Unable to bind the widget" }
        } finally {
            uiAutomation.dropShellPermissionIdentity()
        }
    }

    private fun resizeWidget(sizeDp: Int) {
        val options = Bundle().apply {
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, sizeDp)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, sizeDp)
        }
        AppWidgetManager.getInstance(targetContext).updateAppWidgetOptions(appWidgetId, options)
    }

    private fun dpToPx(dp: Int): Int = (dp * targetContext.resources.displayMetrics.density).roundToInt()

    /**
     * Serves [file] as a document that other apps can overwrite, with a controlled [lastModified].
     */
    private class FakeDocumentProvider(private val file: File) : ContentProvider() {

        var lastModified: Long = 0

        /**
         * A context that resolves every content URI with this provider.
         */
        fun asContext(): Context {
            attachInfo(targetContext, ProviderInfo().apply { authority = DOCUMENT_AUTHORITY })
            val resolver: ContentResolver = ContentResolver.wrap(this)

            return object : ContextWrapper(targetContext) {
                override fun getContentResolver(): ContentResolver = resolver
            }
        }

        override fun onCreate(): Boolean = true

        override fun query(
            uri: Uri,
            projection: Array<out String>?,
            selection: String?,
            selectionArgs: Array<out String>?,
            sortOrder: String?,
        ): Cursor = MatrixCursor(arrayOf(DocumentsContract.Document.COLUMN_LAST_MODIFIED))
            .apply { addRow(arrayOf(lastModified)) }

        override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor =
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)

        override fun getType(uri: Uri): String = "image/png"

        override fun insert(uri: Uri, values: ContentValues?): Uri? = null

        override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

        override fun update(
            uri: Uri,
            values: ContentValues?,
            selection: String?,
            selectionArgs: Array<out String>?,
        ): Int = 0
    }

    private companion object {

        const val HOST_ID = 1

        // Must not contain the package name, or the decoder treats the URI as a file path.
        const val DOCUMENT_AUTHORITY = "documents.test"
    }
}
