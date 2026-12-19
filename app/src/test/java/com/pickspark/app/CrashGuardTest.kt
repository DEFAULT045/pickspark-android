package com.pickspark.app

import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CrashGuardTest {
    @Test
    fun bootCountIncrementsAndResets() {
        val app = ApplicationProvider.getApplicationContext<PickSparkApp>()
        CrashLog.resetBootCount(app)
        assertEquals(1, CrashLog.bumpBootCount(app))
        assertEquals(2, CrashLog.bumpBootCount(app))
        CrashLog.resetBootCount(app)
        assertEquals(1, CrashLog.bumpBootCount(app))
        CrashLog.resetBootCount(app)
    }

    @Test
    fun crashLogEmptyByDefault() {
        val app = ApplicationProvider.getApplicationContext<PickSparkApp>()
        CrashLog.clear(app)
        assertTrue(CrashLog.read(app).isEmpty())
    }
}
