package com.snaptask.app.data.preferences

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class FolderDeleteTest {

    @Test
    fun `deleting one of two same-named folders does not move tasks`() {
        val repository = FolderPreferencesRepository(ApplicationProvider.getApplicationContext<Application>())
        // Renaming onto an existing name leaves two folders called "Nhà".
        repository.saveFolder("congviec", "Nhà", "brief", 0xFF2E5EA8, false)

        assertNull(repository.deleteFolder("congviec"))
        assertEquals("Nhà", repository.deleteFolder("nha"))
    }
}
