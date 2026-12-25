package com.fibelatti.photowidget.platform

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.core.graphics.createBitmap
import androidx.core.graphics.get
import androidx.test.platform.app.InstrumentationRegistry
import com.fibelatti.photowidget.model.PhotoWidget
import com.fibelatti.photowidget.model.PhotoWidgetAspectRatio
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class BitmapKtxTests {

    private val photo: Bitmap = createBitmap(width = 1600, height = 900).apply { eraseColor(Color.RED) }

    @Test
    fun maxDimensionCapsTheLargestSideOfTheCrop() {
        val tall: Bitmap = photo.withRoundedCorners(
            radius = 0f,
            aspectRatio = PhotoWidgetAspectRatio.TALL,
            maxDimension = 400,
        )

        assertThat(tall.height).isEqualTo(400)
        assertThat(tall.width).isIn(250..251)
    }

    @Test
    fun maxDimensionAppliesToShapes() {
        val shape: Bitmap = photo.withPolygonalShape(
            context = InstrumentationRegistry.getInstrumentation().targetContext,
            shapeId = PhotoWidget.DEFAULT_SHAPE_ID,
            shapeRotation = 0,
            maxDimension = 300,
        )

        assertThat(shape.width to shape.height).isEqualTo(300 to 300)
        assertThat(shape[150, 150]).isEqualTo(Color.RED)
    }

    @Test
    fun largePhotoIsHalvedToFitTheSafeDimensionOfShapes() {
        val pixels = IntArray(2000 * 2000) { index -> if (index % 2000 % 4 == 0) Color.WHITE else Color.BLACK }
        val stripes: Bitmap = Bitmap.createBitmap(pixels, 2000, 2000, Bitmap.Config.ARGB_8888)

        val shape: Bitmap = stripes.withPolygonalShape(
            context = InstrumentationRegistry.getInstrumentation().targetContext,
            shapeId = PhotoWidget.DEFAULT_SHAPE_ID,
            shapeRotation = 0,
            maxDimension = 1500,
        )

        // One in four columns is white, so every pixel should settle around a quarter of the range.
        assertThat(shape.width to shape.height).isEqualTo(500 to 500)
        for (x: Int in 200..300) {
            assertThat(Color.red(shape[x, 250])).isIn(56..72)
        }
    }

    @Test
    fun cropIsCenteredWhenScalingDown() {
        // The centered square crop spans from x=350 to x=1250, leaving out both blue bands.
        val banded: Bitmap = createBitmap(width = 1600, height = 900)
        Canvas(banded).apply {
            drawColor(Color.BLUE)
            drawRect(350f, 0f, 800f, 900f, Paint().apply { color = Color.RED })
            drawRect(800f, 0f, 1250f, 900f, Paint().apply { color = Color.GREEN })
        }

        val result: Bitmap = banded.withRoundedCorners(
            radius = 0f,
            aspectRatio = PhotoWidgetAspectRatio.ROUNDED_SQUARE,
            maxDimension = 200,
        )

        assertThat(result.width to result.height).isEqualTo(200 to 200)
        for (y: Int in listOf(0, 100, 199)) {
            assertThat(result[0, y]).isEqualTo(Color.RED)
            assertThat(result[95, y]).isEqualTo(Color.RED)
            assertThat(result[104, y]).isEqualTo(Color.GREEN)
            assertThat(result[199, y]).isEqualTo(Color.GREEN)
        }
    }
}
