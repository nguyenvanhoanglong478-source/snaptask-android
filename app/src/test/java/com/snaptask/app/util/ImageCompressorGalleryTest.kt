package com.snaptask.app.util

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ImageCompressorGalleryTest {

    @Test
    fun `picking a gallery image produces a downscaled copy`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val source = File(context.cacheDir, "gallery.png")
        source.outputStream().use {
            Bitmap.createBitmap(2000, 1000, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, it)
        }

        val result = ImageCompressor.compressUri(context, Uri.fromFile(source))

        val decoded = BitmapFactory.decodeFile(result)
        assertEquals(1280, decoded.width)
        assertEquals(640, decoded.height)
    }
}
