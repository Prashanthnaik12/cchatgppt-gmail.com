package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.engine.MathEvaluator
import com.example.service.TextToSpeechManager
import com.example.service.VoiceAssistantService
import com.example.service.vosk.VoskModelManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AssistantFixesRobolectricTest {

    @Test
    fun `MainActivity launches cleanly without microphone permission`() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).create()
        val activity = controller.get()
        assertNotNull(activity)
        controller.destroy()
    }

    @Test
    fun `VoiceAssistantService refuses foreground start without RECORD_AUDIO`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val started = VoiceAssistantService.startIfPermitted(context, "Test")
        assertFalse(started)
    }

    @Test
    fun `VoskModelManager rejects fake directories and accepts valid nested model`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = VoskModelManager(context)
        val modelDir = manager.getModelDir("en-us")
        modelDir.deleteRecursively()

        // Fake placeholder directory should NOT be treated as installed
        File(modelDir, "am").mkdirs()
        File(modelDir, "model_info.txt").writeText("fake")
        assertFalse(manager.isModelInstalled("en-us"))
        assertNull(manager.resolveModelRootDir("en-us"))

        // Nested valid Vosk archive directory SHOULD resolve cleanly
        val nested = File(modelDir, "vosk-model-small-en-us-0.15")
        File(nested, "am").mkdirs()
        File(nested, "conf").mkdirs()
        File(nested, "am/final.mdl").writeBytes(byteArrayOf(1, 2, 3, 4))
        File(nested, "conf/mfcc.conf").writeText("--use-energy=false")

        assertTrue(manager.isModelInstalled("en-us"))
        assertEquals(nested.canonicalPath, manager.resolveModelRootDir("en-us")?.canonicalPath)

        modelDir.deleteRecursively()
    }

    @Test
    fun `MathEvaluator handles multiplication without corrupting words with x`() {
        assertEquals("10 plus 20 equals 30", MathEvaluator.evaluateSpokenExpression("10 plus 20"))
        assertEquals("6 multiplied by 7 equals 42", MathEvaluator.evaluateSpokenExpression("6 x 7"))
        assertNull(MathEvaluator.evaluateSpokenExpression("text mom about next friday"))
    }

    @Test
    fun `TextToSpeechManager always invokes onDone when uninitialized`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val tts = TextToSpeechManager(context)
        val completed = AtomicBoolean(false)
        tts.speak("Hello offline assistant") {
            completed.set(true)
        }
        assertTrue(completed.get())
        tts.shutdown()
    }
}
