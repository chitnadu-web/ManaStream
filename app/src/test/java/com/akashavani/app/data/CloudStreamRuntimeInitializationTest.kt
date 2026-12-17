package com.akashavani.app.data

import com.lagradost.api.getContext
import com.lagradost.cloudstream3.APIHolder
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], manifest = Config.NONE)
class CloudStreamRuntimeInitializationTest {
    @Test
    fun initializesTheActualApiWithNoProviders() {
        val application = RuntimeEnvironment.getApplication()

        CloudStreamRuntime.initialize(application)
        CloudStreamRuntime.initialize(application)

        assertSame(application.applicationContext, getContext())
        assertTrue(APIHolder.allProviders.isEmpty())
    }
}
