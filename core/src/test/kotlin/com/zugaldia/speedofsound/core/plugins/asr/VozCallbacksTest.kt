package com.zugaldia.speedofsound.core.plugins.asr

import java.math.BigInteger
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class VozCallbacksTest {

    private val keyPair = KeyPairGenerator.getInstance("EC").run {
        initialize(ECGenParameterSpec("secp256r1"))
        generateKeyPair()
    }
    private val message = "license".encodeToByteArray()
    private val signature = Signature.getInstance("SHA256withECDSAinP1363Format").run {
        initSign(keyPair.private)
        update(message)
        sign()
    }
    private val publicKey = (keyPair.public as ECPublicKey).w.let {
        byteArrayOf(4) + it.affineX.toCoordinate() + it.affineY.toCoordinate()
    }

    private fun BigInteger.toCoordinate(): ByteArray {
        val bytes = toByteArray().takeLast(32).toByteArray()
        return ByteArray(32 - bytes.size) + bytes
    }

    @Test
    fun `a valid signature is accepted`() {
        assertTrue(VozCallbacks.isValidSignature(signature, message, publicKey))
    }

    @Test
    fun `a signature for another message is rejected`() {
        assertFalse(VozCallbacks.isValidSignature(signature, "other".encodeToByteArray(), publicKey))
    }

    @Test
    fun `malformed input is rejected`() {
        assertFalse(VozCallbacks.isValidSignature(signature.copyOf(63), message, publicKey))
        assertFalse(VozCallbacks.isValidSignature(signature, message, publicKey.copyOf(64)))
    }
}
