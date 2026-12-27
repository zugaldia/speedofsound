package com.zugaldia.speedofsound.core.plugins.asr

import com.zugaldia.speedofsound.core.getDataDir
import org.slf4j.LoggerFactory
import java.lang.foreign.Arena
import java.lang.foreign.FunctionDescriptor
import java.lang.foreign.Linker
import java.lang.foreign.MemorySegment
import java.lang.foreign.SymbolLookup
import java.lang.foreign.ValueLayout.ADDRESS
import java.lang.foreign.ValueLayout.JAVA_BYTE
import java.lang.foreign.ValueLayout.JAVA_INT
import java.lang.invoke.MethodHandle
import java.lang.invoke.MethodHandles
import java.math.BigInteger
import java.nio.file.Path
import java.security.AlgorithmParameters
import java.security.KeyFactory
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.security.spec.ECParameterSpec
import java.security.spec.ECPoint
import java.security.spec.ECPublicKeySpec
import kotlin.io.path.isRegularFile

/**
 * Bindings for the C ABI of libVozNode.so, which scripts/build-voz.sh builds from the Desert Ant SDK.
 */
internal object VozNative {
    const val LIBRARY_ENVIRONMENT_VARIABLE = "SOS_VOZ_LIBRARY"
    private const val LIBRARY_NAME = "libVozNode.so"
    private const val MODEL_NAME = "voz"

    private val log = LoggerFactory.getLogger(VozNative::class.java)
    private val library: Library by lazy { Library(libraryPath()) }

    fun libraryPath(): Path = System.getenv(LIBRARY_ENVIRONMENT_VARIABLE)?.takeIf { it.isNotEmpty() }
        ?.let { Path.of(it) }
        ?: getDataDir().resolve("lib").resolve(LIBRARY_NAME)

    fun isAvailable(): Boolean = libraryPath().isRegularFile()

    /**
     * Creates a recognizer for the model files in [modelPath]. The model itself loads on the first transcription.
     */
    fun create(modelPath: Path): Recognizer {
        check(isAvailable()) { "Voz library not found at ${libraryPath()}, build it with: make voz-lib" }
        check(library.isCurlAvailable()) { "Voz needs libcurl.so.4, which could not be loaded" }
        library.installCallbacks()
        return Recognizer(library, library.create(modelPath))
    }

    /**
     * A native recognizer. Calls are serialized, so closing waits for a transcription in progress.
     */
    class Recognizer(private val library: Library, handle: MemorySegment) : AutoCloseable {
        private var handle: MemorySegment? = handle

        @Synchronized
        fun transcribe(samples: FloatArray, sampleRate: Int): String {
            val current = handle ?: error("Voz recognizer is closed")
            val payload = library.run(current, VozCodec.encodeInput(samples, sampleRate))
            return VozCodec.decodeText(payload)
        }

        @Synchronized
        override fun close() {
            handle?.let { library.destroy(it) }
            handle = null
        }
    }

    /**
     * The loaded library. It stays loaded for the lifetime of the process.
     */
    class Library(path: Path) {
        private val linker = Linker.nativeLinker()
        private val symbols = SymbolLookup.libraryLookup(path, Arena.global())

        private val curlAvailable = bind("dal_curl_available", FunctionDescriptor.of(JAVA_INT))
        private val setLicenseVerifier =
            bind("dal_set_license_verifier", FunctionDescriptor.of(JAVA_INT, ADDRESS))
        private val setLogger = bind("dal_set_logger", FunctionDescriptor.of(JAVA_INT, ADDRESS))
        private val create = bind("voz_create", FunctionDescriptor.of(ADDRESS, ADDRESS, ADDRESS, ADDRESS))
        private val destroy = bind("dal_destroy", FunctionDescriptor.ofVoid(ADDRESS))
        private val run = bind(
            "dal_run",
            FunctionDescriptor.of(ADDRESS, ADDRESS, ADDRESS, JAVA_INT, ADDRESS, JAVA_INT, ADDRESS, ADDRESS)
        )
        private val bufferFree = bind("dal_buffer_free", FunctionDescriptor.ofVoid(ADDRESS))

        private val verifierStub = upcall(
            "verifyLicense", FunctionDescriptor.of(JAVA_INT, ADDRESS, JAVA_INT, ADDRESS, JAVA_INT, ADDRESS, JAVA_INT)
        )
        private val loggerStub = upcall("logMessage", FunctionDescriptor.ofVoid(JAVA_INT, ADDRESS, ADDRESS))

        fun isCurlAvailable(): Boolean = curlAvailable.invoke() as Int != 0

        /**
         * The SDK has no signature check of its own on Linux, so the host provides one. Must run before a model loads.
         */
        fun installCallbacks() {
            setLicenseVerifier.invoke(verifierStub) as Int
            setLogger.invoke(loggerStub) as Int
        }

        fun create(modelPath: Path): MemorySegment = Arena.ofConfined().use { arena ->
            val handle = create.invoke(
                arena.allocateFrom(MODEL_NAME), MemorySegment.NULL, arena.allocateFrom(modelPath.toString())
            ) as MemorySegment
            check(handle != MemorySegment.NULL) { "Could not create the Voz recognizer" }
            handle
        }

        fun destroy(handle: MemorySegment) {
            destroy.invoke(handle)
        }

        fun run(handle: MemorySegment, input: ByteArray): ByteArray = Arena.ofConfined().use { arena ->
            val inputSegment = arena.allocate(input.size.toLong()).copyFrom(MemorySegment.ofArray(input))
            val result = run.invoke(
                handle, inputSegment, input.size,
                MemorySegment.NULL, 0, MemorySegment.NULL, MemorySegment.NULL
            ) as MemorySegment
            check(result != MemorySegment.NULL) { "Voz transcription failed, see the log for details" }
            try {
                // A big-endian length, then the payload
                val size = result.reinterpret(Int.SIZE_BYTES.toLong()).asByteBuffer().getInt()
                result.reinterpret(Int.SIZE_BYTES.toLong() + size)
                    .asSlice(Int.SIZE_BYTES.toLong())
                    .toArray(JAVA_BYTE)
            } finally {
                bufferFree.invoke(result)
            }
        }

        private fun bind(name: String, descriptor: FunctionDescriptor): MethodHandle =
            linker.downcallHandle(symbols.findOrThrow(name), descriptor)

        private fun upcall(name: String, descriptor: FunctionDescriptor): MemorySegment {
            val target = MethodHandles.lookup().findStatic(VozCallbacks::class.java, name, descriptor.toMethodType())
            return linker.upcallStub(target, descriptor, Arena.global())
        }
    }

    internal fun log(level: Int, message: String) {
        when (level) {
            LEVEL_DEBUG -> log.debug(message)
            LEVEL_INFO -> log.info(message)
            LEVEL_WARNING -> log.warn(message)
            else -> log.error(message)
        }
    }

    private const val LEVEL_DEBUG = 0
    private const val LEVEL_INFO = 1
    private const val LEVEL_WARNING = 2
}

/**
 * Functions the native library calls, possibly from its own threads. An exception that escapes one of them ends the
 * process, so they catch everything.
 */
internal object VozCallbacks {
    private const val COORDINATE_SIZE = 32
    private const val SIGNATURE_SIZE = 2 * COORDINATE_SIZE
    private const val PUBLIC_KEY_SIZE = 1 + 2 * COORDINATE_SIZE
    private const val UNCOMPRESSED_POINT: Byte = 4

    @JvmStatic
    @Suppress("LongParameterList")
    fun verifyLicense(
        signature: MemorySegment, signatureSize: Int,
        message: MemorySegment, messageSize: Int,
        publicKey: MemorySegment, publicKeySize: Int,
    ): Int = runCatching {
        isValidSignature(
            signature.toByteArray(signatureSize), message.toByteArray(messageSize), publicKey.toByteArray(publicKeySize)
        )
    }.getOrDefault(false).let { if (it) 1 else 0 }

    @JvmStatic
    fun logMessage(level: Int, source: MemorySegment, message: MemorySegment) {
        runCatching { VozNative.log(level, "[${source.toText()}] ${message.toText()}") }.getOrDefault(Unit)
    }

    /**
     * Checks an ES256 signature (r and s concatenated) against an uncompressed P-256 public key.
     */
    fun isValidSignature(signature: ByteArray, message: ByteArray, publicKey: ByteArray): Boolean {
        val isWellFormed = signature.size == SIGNATURE_SIZE && publicKey.size == PUBLIC_KEY_SIZE &&
            publicKey[0] == UNCOMPRESSED_POINT
        if (!isWellFormed) { return false }

        val curve = AlgorithmParameters.getInstance("EC").apply { init(ECGenParameterSpec("secp256r1")) }
        val point = ECPoint(
            BigInteger(1, publicKey.copyOfRange(1, 1 + COORDINATE_SIZE)),
            BigInteger(1, publicKey.copyOfRange(1 + COORDINATE_SIZE, PUBLIC_KEY_SIZE))
        )
        val keySpec = ECPublicKeySpec(point, curve.getParameterSpec(ECParameterSpec::class.java))
        return Signature.getInstance("SHA256withECDSAinP1363Format").run {
            initVerify(KeyFactory.getInstance("EC").generatePublic(keySpec))
            update(message)
            verify(signature)
        }
    }

    private fun MemorySegment.toByteArray(size: Int): ByteArray = reinterpret(size.toLong()).toArray(JAVA_BYTE)

    private fun MemorySegment.toText(): String =
        if (this == MemorySegment.NULL) "" else reinterpret(Long.MAX_VALUE).getString(0)
}
