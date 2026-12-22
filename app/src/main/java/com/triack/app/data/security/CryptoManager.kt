package com.triack.app.data.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.nio.ByteBuffer
import java.security.GeneralSecurityException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

interface SecretKeyProvider {
    fun getOrCreateSecretKey(alias: String): SecretKey
}

@Singleton
class AndroidKeyStoreSecretKeyProvider @Inject constructor() : SecretKeyProvider {

    override fun getOrCreateSecretKey(alias: String): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE_PROVIDER).apply { load(null) }
        val existingKey = keyStore.getKey(alias, null) as? SecretKey
        if (existingKey != null) {
            return existingKey
        }

        val keyGenerator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            ANDROID_KEYSTORE_PROVIDER,
        )
        val spec = KeyGenParameterSpec.Builder(
            alias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(AES_KEY_SIZE_BITS)
            .setRandomizedEncryptionRequired(true)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    private companion object {
        const val ANDROID_KEYSTORE_PROVIDER = "AndroidKeyStore"
        const val AES_KEY_SIZE_BITS = 256
    }
}

@Singleton
class CryptoManager @Inject constructor(
    private val secretKeyProvider: SecretKeyProvider,
) {
    fun encrypt(
        plaintext: String,
        associatedData: String,
        keyAlias: String = DEFAULT_KEY_ALIAS,
    ): String {
        val secretKey = secretKeyProvider.getOrCreateSecretKey(keyAlias)
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey)
        cipher.updateAAD(associatedData.toByteArray(Charsets.UTF_8))

        val iv = cipher.iv ?: throw GeneralSecurityException("Cipher generated null IV")
        require(iv.size in 12..16) { "Unexpected GCM IV length: ${iv.size}" }

        val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val payload = ByteBuffer.allocate(2 + iv.size + ciphertext.size)
            .put(PAYLOAD_FORMAT_VERSION)
            .put(iv.size.toByte())
            .put(iv)
            .put(ciphertext)
            .array()

        return Base64.encodeToString(payload, Base64.NO_WRAP)
    }

    fun decrypt(
        encodedPayload: String,
        associatedData: String,
        keyAlias: String = DEFAULT_KEY_ALIAS,
    ): String {
        val raw = Base64.decode(encodedPayload, Base64.NO_WRAP)
        require(raw.size > 2) { "Encrypted payload too short" }

        val buffer = ByteBuffer.wrap(raw)
        val version = buffer.get()
        if (version != PAYLOAD_FORMAT_VERSION) {
            throw GeneralSecurityException("Unsupported cipher payload version: $version")
        }

        val ivLength = buffer.get().toInt() and 0xFF
        require(ivLength in 12..16 && raw.size > 2 + ivLength) {
            "Corrupt GCM IV length: $ivLength"
        }

        val iv = ByteArray(ivLength).also { buffer.get(it) }
        val ciphertext = ByteArray(buffer.remaining()).also { buffer.get(it) }

        val secretKey = secretKeyProvider.getOrCreateSecretKey(keyAlias)
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
        cipher.updateAAD(associatedData.toByteArray(Charsets.UTF_8))

        val plaintextBytes = cipher.doFinal(ciphertext)
        return String(plaintextBytes, Charsets.UTF_8)
    }

    companion object {
        const val DEFAULT_KEY_ALIAS = "triack_vault_master_aes256_v1"
        private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
        private const val PAYLOAD_FORMAT_VERSION: Byte = 1
        private const val GCM_TAG_LENGTH_BITS = 128
    }
}
