package com.example.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Mac
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import javax.crypto.KeyGenerator

class PasswordHasher {

    private val random = SecureRandom()

    fun hashPassword(password: String): Pair<String, String> {
        val saltBytes = ByteArray(16)
        random.nextBytes(saltBytes)
        val saltBase64 = Base64.encodeToString(saltBytes, Base64.NO_WRAP)
        val hashBase64 = computeHash(password, saltBytes)
        return saltBase64 to hashBase64
    }

    fun verifyPassword(password: String, saltBase64: String, expectedHashBase64: String): Boolean {
        if (saltBase64.isBlank() || expectedHashBase64.isBlank()) return false
        return try {
            val saltBytes = Base64.decode(saltBase64, Base64.NO_WRAP)
            val actualHash = computeHash(password, saltBytes)
            MessageDigest.isEqual(
                actualHash.toByteArray(Charsets.UTF_8),
                expectedHashBase64.toByteArray(Charsets.UTF_8)
            )
        } catch (_: Exception) {
            false
        }
    }

    private fun computeHash(password: String, saltBytes: ByteArray): String {
        val spec = PBEKeySpec(password.toCharArray(), saltBytes, 12_000, 256)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val derived = factory.generateSecret(spec).encoded
        val sealed = sealWithKeystoreIfAvailable(derived)
        return Base64.encodeToString(sealed, Base64.NO_WRAP)
    }

    private fun sealWithKeystoreIfAvailable(input: ByteArray): ByteArray {
        return try {
            val key = getOrCreateKeystoreHmacKey() ?: return input
            val mac = Mac.getInstance("HmacSHA256")
            mac.init(key)
            mac.doFinal(input)
        } catch (_: Throwable) {
            input
        }
    }

    private fun getOrCreateKeystoreHmacKey(): SecretKey? {
        return try {
            val keyStore = KeyStore.getInstance("AndroidKeyStore")
            keyStore.load(null)
            val alias = "quickpos_pin_hmac_key"
            if (keyStore.containsAlias(alias)) {
                keyStore.getKey(alias, null) as? SecretKey
            } else {
                val generator = KeyGenerator.getInstance(
                    KeyProperties.KEY_ALGORITHM_HMAC_SHA256,
                    "AndroidKeyStore"
                )
                generator.init(
                    KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_SIGN)
                        .build()
                )
                generator.generateKey()
            }
        } catch (_: Throwable) {
            null
        }
    }
}
