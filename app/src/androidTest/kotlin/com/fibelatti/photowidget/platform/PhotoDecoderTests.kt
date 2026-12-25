package com.fibelatti.photowidget.platform

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.core.graphics.createBitmap
import androidx.core.graphics.get
import androidx.test.platform.app.InstrumentationRegistry
import coil3.ImageLoader
import coil3.request.allowHardware
import coil3.transform.Transformation
import com.fibelatti.photowidget.model.PhotoWidgetAspectRatio
import com.fibelatti.photowidget.model.PhotoWidgetBorder
import com.fibelatti.photowidget.model.PhotoWidgetColors
import com.fibelatti.photowidget.model.PhotoWidgetCustomAspectRatio
import com.google.common.truth.Truth.assertThat
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test

class PhotoDecoderTests {

    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val imageLoader: ImageLoader = ImageLoader.Builder(context).allowHardware(enable = false).build()
    private val decoder = PhotoDecoder(context = context, imageLoader = imageLoader)
    private val photoFile: File = File.createTempFile("photo-decoder", ".png", context.cacheDir)

    @After
    fun tearDown() {
        imageLoader.shutdown()
        photoFile.delete()
    }

    @Test
    fun wholePhotoFitsMaxDimensionWithoutCrop() {
        assertThat(decodedSize(width = 1600, height = 900, maxDimension = 800)).isEqualTo(800 to 450)
    }

    @Test
    fun widePhotoCoversTallCrop() {
        val size: Pair<Int, Int> = decodedSize(
            width = 1600,
            height = 900,
            maxDimension = 450,
            cropAspectRatio = 10f / 16f,
        )

        assertThat(size).isEqualTo(800 to 450)
    }

    @Test
    fun tallPhotoCoversWideCrop() {
        val size: Pair<Int, Int> = decodedSize(
            width = 900,
            height = 1600,
            maxDimension = 450,
            cropAspectRatio = 16f / 10f,
        )

        assertThat(size).isEqualTo(450 to 800)
    }

    @Test
    fun smallPhotoIsNotScaledUpToCoverTheCrop() {
        val size: Pair<Int, Int> = decodedSize(
            width = 320,
            height = 180,
            maxDimension = 1000,
            cropAspectRatio = 1f,
        )

        assertThat(size).isEqualTo(320 to 180)
    }

    @Test
    fun transformationReducesTheRadiusOfSmallPhotos() {
        writeBitmapToPhotoFile(width = 100, height = 100)

        val result: Bitmap = decode(
            maxDimension = 400,
            cropAspectRatio = 1f,
            transformations = listOf(
                RoundedCornersTransformation(
                    context = context,
                    aspectRatio = PhotoWidgetAspectRatio.ROUNDED_SQUARE,
                    customAspectRatio = PhotoWidgetCustomAspectRatio.DEFAULT,
                    radius = 80f,
                    colors = PhotoWidgetColors(),
                    border = PhotoWidgetBorder.None,
                ),
            ),
        )

        // The radius should be 20 px: an 80 px one would leave (22, 0) outside the corner.
        assertThat(result.width to result.height).isEqualTo(100 to 100)
        assertThat(Color.alpha(result[0, 0])).isEqualTo(0)
        assertThat(result[22, 0]).isEqualTo(Color.RED)
    }

    private fun decodedSize(
        width: Int,
        height: Int,
        maxDimension: Int,
        cropAspectRatio: Float? = null,
    ): Pair<Int, Int> {
        writeBitmapToPhotoFile(width = width, height = height)

        val decoded: Bitmap = decode(maxDimension = maxDimension, cropAspectRatio = cropAspectRatio)

        return decoded.width to decoded.height
    }

    private fun writeBitmapToPhotoFile(width: Int, height: Int) {
        val photo: Bitmap = createBitmap(width = width, height = height).apply { eraseColor(Color.RED) }
        photoFile.outputStream().use { photo.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun decode(
        maxDimension: Int,
        cropAspectRatio: Float? = null,
        transformations: List<Transformation> = emptyList(),
    ): Bitmap = runBlocking {
        requireNotNull(
            decoder.decode(
                data = photoFile.path,
                maxDimension = maxDimension,
                cropAspectRatio = cropAspectRatio,
                transformations = transformations,
            ),
        )
    }
}
