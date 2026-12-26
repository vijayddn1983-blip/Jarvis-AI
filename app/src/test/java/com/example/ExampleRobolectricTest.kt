package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.ai.AgentStep
import com.example.data.ai.StepJsonCodec
import com.example.data.ai.StepStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Jarvis", appName)
        assertTrue("Expected non-blank app_name", appName.isNotBlank())
    }

    @Test
    fun stepJsonCodec_roundTripsSteps() {
        val original = listOf(
            AgentStep("Open YouTube", StepStatus.DONE),
            AgentStep("Search videos", StepStatus.WAITING_CONFIRM)
        )
        val decoded = StepJsonCodec.decode(StepJsonCodec.encode(original))
        assertEquals(original.size, decoded.size)
        assertEquals("Open YouTube", decoded[0].title)
        assertEquals(StepStatus.WAITING_CONFIRM, decoded[1].status)
    }
}
