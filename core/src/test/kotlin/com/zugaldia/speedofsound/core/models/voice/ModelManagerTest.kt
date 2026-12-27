package com.zugaldia.speedofsound.core.models.voice

import com.sun.net.httpserver.HttpServer
import com.zugaldia.speedofsound.core.plugins.asr.AsrProvider
import kotlinx.coroutines.runBlocking
import java.net.InetAddress
import java.net.InetSocketAddress
import java.nio.file.Path
import java.security.MessageDigest
import kotlin.io.path.createTempDirectory
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.readBytes
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ModelManagerTest {

    private val files = mapOf(
        "meta.json" to "{}".encodeToByteArray(),
        "ant/encoder.bin" to ByteArray(100_000) { it.toByte() },
    )
    private val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0).apply {
        createContext("/") { exchange ->
            val body = files.getValue(exchange.requestURI.path.removePrefix("/"))
            exchange.sendResponseHeaders(200, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }
        start()
    }
    private val tempDir = createTempDirectory("sos-test")

    @AfterTest
    fun tearDown() {
        server.stop(0)
        tempDir.toFile().deleteRecursively()
    }

    private fun sha256(data: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(data).joinToString("") { "%02x".format(it) }

    private fun createManager(checksum: (ByteArray) -> String): ModelManager {
        val model = VoiceModel(
            id = MODEL_ID,
            name = "Test Model",
            provider = AsrProvider.VOZ,
            components = files.map { (name, data) ->
                VoiceModelFile(name, "http://localhost:${server.address.port}/$name", checksum(data))
            }
        )
        return ModelManager(
            pathProvider = object : PathProvider {
                override fun getDataDir(): Path = tempDir.resolve("data")
                override fun getCacheDir(): Path = tempDir.resolve("cache")
            },
            voiceModelCatalog = object : VoiceModelCatalog {
                override fun getModel(modelId: String): VoiceModel? = model.takeIf { it.id == modelId }
                override fun getDefaultModelId(): String = MODEL_ID
            }
        )
    }

    @Test
    fun `a model without an archive downloads each component, including nested ones`() = runBlocking {
        val manager = createManager(::sha256)
        manager.downloadModel(MODEL_ID).getOrThrow()
        assertTrue(manager.isModelDownloaded(MODEL_ID))
        files.forEach { (name, data) ->
            assertContentEquals(data, manager.getModelPath(MODEL_ID).resolve(name).readBytes())
        }
        assertTrue(tempDir.resolve("cache").listDirectoryEntries().isEmpty())
    }

    @Test
    fun `a component with the wrong checksum fails the download and installs nothing`() = runBlocking {
        val manager = createManager { "0".repeat(64) }
        assertTrue(manager.downloadModel(MODEL_ID).isFailure)
        assertFalse(manager.isModelDownloaded(MODEL_ID))
        assertTrue(manager.getModelPath(MODEL_ID).listDirectoryEntries().isEmpty())
    }

    companion object {
        private const val MODEL_ID = "test-model"
    }
}
