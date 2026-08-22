package com.example.vpn.core.crypto

import java.nio.ByteBuffer
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.PublicKey
import java.security.SecureRandom
import java.security.Security
import java.security.spec.ECGenParameterSpec
import java.security.spec.X509EncodedKeySpec
import java.util.Arrays
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * High-performance, production-grade cryptographic engine for Java VPN.
 *
 * Implements:
 * - ECDH (Elliptic Curve Diffie-Hellman on Curve secp256r1/prime256v1) for Ephemeral Key Exchange (PFS)
 * - HKDF-SHA256 (RFC 5869) key derivation
 * - AES-256-GCM (NIST SP 800-38D) Authenticated Encryption with Associated Data (AEAD)
 * - 96-bit Nonce construction using explicit sequence numbers and salt
 * - HMAC-SHA256 for Handshake & Packet Integrity Verification
 * - Constant-time comparisons and secure memory wipe utilities
 */
object VpnCrypto {

    const val AES_KEY_SIZE_BYTES = 32 // 256 bits
    const val GCM_NONCE_SIZE_BYTES = 12 // 96 bits
    const val GCM_TAG_LENGTH_BITS = 128 // 16 bytes
    const val HMAC_KEY_SIZE_BYTES = 32
    private const val EC_CURVE = "secp256r1"
    private const val HMAC_ALGO = "HmacSHA256"

    private val secureRandom = SecureRandom()

    fun getSecureRandom(): SecureRandom = secureRandom

    /**
     * Generates a cryptographically strong random byte array.
     */
    fun randomBytes(length: Int): ByteArray {
        val bytes = ByteArray(length)
        secureRandom.nextBytes(bytes)
        return bytes
    }

    /**
     * Generates an Ephemeral EC KeyPair for Diffie-Hellman Key Exchange.
     */
    fun generateEcKeyPair(): KeyPair {
        val kpg = KeyPairGenerator.getInstance("EC")
        val ecSpec = ECGenParameterSpec(EC_CURVE)
        kpg.initialize(ecSpec, secureRandom)
        return kpg.generateKeyPair()
    }

    /**
     * Computes the shared secret using ECDH.
     */
    fun computeSharedSecret(privateKey: PrivateKey, peerPublicKeyBytes: ByteArray): ByteArray {
        val keyFactory = KeyFactory.getInstance("EC")
        val pubKeySpec = X509EncodedKeySpec(peerPublicKeyBytes)
        val peerPublicKey: PublicKey = keyFactory.generatePublic(pubKeySpec)

        val keyAgreement = KeyAgreement.getInstance("ECDH")
        keyAgreement.init(privateKey)
        keyAgreement.doPhase(peerPublicKey, true)
        return keyAgreement.generateSecret()
    }

    /**
     * HKDF Extract and Expand (RFC 5869) using SHA-256 to derive encryption keys and salts.
     */
    fun hkdfExtractAndExpand(
        salt: ByteArray,
        ikm: ByteArray,
        info: ByteArray,
        outputLength: Int
    ): ByteArray {
        val mac = Mac.getInstance(HMAC_ALGO)
        val saltKey = if (salt.isEmpty()) ByteArray(32) else salt
        mac.init(SecretKeySpec(saltKey, HMAC_ALGO))
        val prk = mac.doFinal(ikm)

        val okm = ByteArray(outputLength)
        var t = ByteArray(0)
        var offset = 0
        var counter = 1.toByte()

        val expandMac = Mac.getInstance(HMAC_ALGO)
        expandMac.init(SecretKeySpec(prk, HMAC_ALGO))

        while (offset < outputLength) {
            expandMac.reset()
            if (t.isNotEmpty()) {
                expandMac.update(t)
            }
            expandMac.update(info)
            expandMac.update(counter)
            t = expandMac.doFinal()

            val toCopy = Math.min(t.size, outputLength - offset)
            System.arraycopy(t, 0, okm, offset, toCopy)
            offset += toCopy
            counter++
        }

        // Clean up PRK
        Arrays.fill(prk, 0.toByte())
        return okm
    }

    /**
     * Derives Client -> Server and Server -> Client symmetric session keys & IV salts from shared secret.
     */
    fun deriveSessionKeys(
        sharedSecret: ByteArray,
        clientRandom: ByteArray,
        serverRandom: ByteArray
    ): DerivedSessionKeys {
        val salt = MessageDigest.getInstance("SHA-256").digest(clientRandom + serverRandom)
        val info = "JavaVPN-Session-v1".toByteArray(Charsets.UTF_8)

        // Derive 32 bytes Client Key, 32 bytes Server Key, 12 bytes Client Salt, 12 bytes Server Salt = 88 bytes
        val keyMaterial = hkdfExtractAndExpand(salt, sharedSecret, info, 88)

        val clientKey = ByteArray(32)
        val serverKey = ByteArray(32)
        val clientSalt = ByteArray(12)
        val serverSalt = ByteArray(12)

        System.arraycopy(keyMaterial, 0, clientKey, 0, 32)
        System.arraycopy(keyMaterial, 32, serverKey, 0, 32)
        System.arraycopy(keyMaterial, 64, clientSalt, 0, 12)
        System.arraycopy(keyMaterial, 76, serverSalt, 0, 12)

        Arrays.fill(keyMaterial, 0.toByte())
        return DerivedSessionKeys(clientKey, serverKey, clientSalt, serverSalt)
    }

    /**
     * Constructs a 96-bit GCM Nonce by XORing the base IV salt with the 64-bit packet sequence number.
     */
    fun buildNonce(ivSalt: ByteArray, sequenceNumber: Long): ByteArray {
        val nonce = ivSalt.copyOf(GCM_NONCE_SIZE_BYTES)
        val seqBytes = ByteBuffer.allocate(8).putLong(sequenceNumber).array()
        // XOR sequence number into last 8 bytes of the 12-byte nonce
        for (i in 0 until 8) {
            nonce[4 + i] = (nonce[4 + i].toInt() xor seqBytes[i].toInt()).toByte()
        }
        return nonce
    }

    /**
     * Encrypts plaintext IP packet using AES-256-GCM.
     */
    fun encrypt(
        key: ByteArray,
        nonce: ByteArray,
        associatedData: ByteArray?,
        plaintext: ByteArray,
        offset: Int,
        length: Int
    ): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        val keySpec = SecretKeySpec(key, "AES")
        val gcmSpec = GCMParameterSpec(GCM_TAG_LENGTH_BITS, nonce)
        cipher.init(Cipher.ENCRYPT_MODE, keySpec, gcmSpec)

        if (associatedData != null && associatedData.isNotEmpty()) {
            cipher.updateAAD(associatedData)
        }

        return cipher.doFinal(plaintext, offset, length)
    }

    /**
     * Decrypts ciphertext and verifies GCM authentication tag.
     */
    fun decrypt(
        key: ByteArray,
        nonce: ByteArray,
        associatedData: ByteArray?,
        ciphertext: ByteArray,
        offset: Int,
        length: Int
    ): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        val keySpec = SecretKeySpec(key, "AES")
        val gcmSpec = GCMParameterSpec(GCM_TAG_LENGTH_BITS, nonce)
        cipher.init(Cipher.DECRYPT_MODE, keySpec, gcmSpec)

        if (associatedData != null && associatedData.isNotEmpty()) {
            cipher.updateAAD(associatedData)
        }

        return cipher.doFinal(ciphertext, offset, length)
    }

    /**
     * Computes HMAC-SHA256 authentication tag.
     */
    fun computeHmac(key: ByteArray, data: ByteArray): ByteArray {
        val mac = Mac.getInstance(HMAC_ALGO)
        mac.init(SecretKeySpec(key, HMAC_ALGO))
        return mac.doFinal(data)
    }

    /**
     * Constant-time equality check to prevent timing side-channel attacks.
     */
    fun constantTimeEquals(a: ByteArray, b: ByteArray): Boolean {
        return MessageDigest.isEqual(a, b)
    }

    /**
     * Overwrite sensitive key material in memory with zeros.
     */
    fun wipe(byteArray: ByteArray?) {
        if (byteArray != null) {
            Arrays.fill(byteArray, 0.toByte())
        }
    }
}

data class DerivedSessionKeys(
    val clientKey: ByteArray,
    val serverKey: ByteArray,
    val clientSalt: ByteArray,
    val serverSalt: ByteArray
) {
    fun wipe() {
        VpnCrypto.wipe(clientKey)
        VpnCrypto.wipe(serverKey)
        VpnCrypto.wipe(clientSalt)
        VpnCrypto.wipe(serverSalt)
    }
}
