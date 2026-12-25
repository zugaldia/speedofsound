package com.zugaldia.speedofsound.core.plugins.director

import com.zugaldia.speedofsound.core.audio.AudioInputDevice
import com.zugaldia.speedofsound.core.models.text.TextModel
import com.zugaldia.speedofsound.core.plugins.AppPluginCategory
import com.zugaldia.speedofsound.core.plugins.AppPluginRegistry
import com.zugaldia.speedofsound.core.plugins.asr.AsrPlugin
import com.zugaldia.speedofsound.core.plugins.asr.AsrRequest
import com.zugaldia.speedofsound.core.plugins.asr.AsrResponse
import com.zugaldia.speedofsound.core.plugins.asr.DEFAULT_MAX_RECORDING_DURATION_MS
import com.zugaldia.speedofsound.core.plugins.asr.SherpaWhisperAsrOptions
import com.zugaldia.speedofsound.core.plugins.llm.GoogleLlmOptions
import com.zugaldia.speedofsound.core.plugins.llm.LlmPlugin
import com.zugaldia.speedofsound.core.plugins.llm.LlmRequest
import com.zugaldia.speedofsound.core.plugins.llm.LlmResponse
import com.zugaldia.speedofsound.core.plugins.recorder.RecorderOptions
import com.zugaldia.speedofsound.core.plugins.recorder.RecorderPlugin
import com.zugaldia.speedofsound.core.plugins.recorder.RecorderResponse
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.measureTime

class DefaultDirectorTest {

    private class FakeRecorder : RecorderPlugin<RecorderOptions>(RecorderOptions()) {
        override val id = "FAKE_RECORDER"

        @Volatile
        private var isRecording = false

        override fun isCurrentlyRecording() = isRecording
        override fun startRecording() { isRecording = true }
        override fun stopRecording(): Result<RecorderResponse> {
            isRecording = false
            return Result.success(RecorderResponse(ByteArray(2)))
        }
        override fun getAvailableDevices() = emptyList<AudioInputDevice>()
    }

    private class FakeAsr(
        override val id: String = "FAKE_ASR",
        override val maxRecordingDurationMs: Long = DEFAULT_MAX_RECORDING_DURATION_MS,
    ) : AsrPlugin<SherpaWhisperAsrOptions>(SherpaWhisperAsrOptions()) {
        override fun transcribe(request: AsrRequest) = Result.success(AsrResponse("text"))
    }

    private class SlowLlm : LlmPlugin<GoogleLlmOptions>(GoogleLlmOptions()) {
        override val id = "SLOW_LLM"
        override fun generate(request: LlmRequest): Result<LlmResponse> {
            Thread.sleep(3_000L) // Blocks, like the real clients
            return Result.success(LlmResponse("polished"))
        }
        override fun listModels() = Result.success(emptyList<TextModel>())
    }

    @Test
    fun `a blocked LLM request does not delay the raw transcription past the timeout`() = runBlocking {
        val recorder = FakeRecorder()
        val registry = AppPluginRegistry().apply {
            register(AppPluginCategory.RECORDER, recorder)
            register(AppPluginCategory.ASR, FakeAsr())
            register(AppPluginCategory.LLM, SlowLlm())
            setActiveById(AppPluginCategory.RECORDER, recorder.id)
            setActiveById(AppPluginCategory.ASR, "FAKE_ASR")
            setActiveById(AppPluginCategory.LLM, "SLOW_LLM")
        }
        val director = DefaultDirector(registry, DirectorOptions(enableTextProcessing = true, llmTimeoutMs = 100L))
        val completed = async(start = CoroutineStart.UNDISPATCHED) {
            director.events.filterIsInstance<DirectorEvent.PipelineCompleted>().first()
        }

        director.start()
        val elapsed = measureTime { director.stop() }
        assertTrue(elapsed < 2.seconds, "Took $elapsed")
        assertEquals("text", completed.await().finalResult)
        director.shutdown()
    }

    @Test
    fun `cancelling while polishing does not complete the pipeline`() = runBlocking {
        val recorder = FakeRecorder()
        val registry = AppPluginRegistry().apply {
            register(AppPluginCategory.RECORDER, recorder)
            register(AppPluginCategory.ASR, FakeAsr())
            register(AppPluginCategory.LLM, SlowLlm())
            setActiveById(AppPluginCategory.RECORDER, recorder.id)
            setActiveById(AppPluginCategory.ASR, "FAKE_ASR")
            setActiveById(AppPluginCategory.LLM, "SLOW_LLM")
        }
        val director = DefaultDirector(registry, DirectorOptions(enableTextProcessing = true, llmTimeoutMs = 500L))
        val events = mutableListOf<Any>()
        val collector = launch(start = CoroutineStart.UNDISPATCHED) { director.events.collect { events.add(it) } }
        val polishing = async(start = CoroutineStart.UNDISPATCHED) {
            director.events.filterIsInstance<DirectorEvent.PolishingStarted>().first()
        }

        director.start()
        val stop = launch { director.stop() }
        polishing.await()
        director.cancel()
        stop.join()
        delay(100.milliseconds) // Let the collector receive the last events

        assertTrue(DirectorEvent.PipelineCancelled in events)
        assertFalse(events.any { it is DirectorEvent.PipelineCompleted })
        collector.cancel()
        director.shutdown()
    }

    @Test
    fun `recording stops at the limit of the active ASR plugin`() = runBlocking {
        val recorder = FakeRecorder()
        val registry = AppPluginRegistry().apply {
            register(AppPluginCategory.RECORDER, recorder)
            register(AppPluginCategory.ASR, FakeAsr("LONG", maxRecordingDurationMs = 60_000L))
            register(AppPluginCategory.ASR, FakeAsr("SHORT", maxRecordingDurationMs = 100L))
            setActiveById(AppPluginCategory.RECORDER, recorder.id)
            setActiveById(AppPluginCategory.ASR, "LONG")
        }
        val director = DefaultDirector(registry)

        director.start()
        delay(500.milliseconds)
        assertTrue(recorder.isCurrentlyRecording())
        director.stop()

        // The limit follows a change of model
        registry.setActiveById(AppPluginCategory.ASR, "SHORT")
        director.start()
        withTimeout(5.seconds) {
            while (recorder.isCurrentlyRecording()) { delay(10.milliseconds) }
        }
        assertFalse(recorder.isCurrentlyRecording())
        director.shutdown()
    }
}
