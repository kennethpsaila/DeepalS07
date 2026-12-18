package com.deepalhome.app.api

import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.Signature
import java.security.interfaces.RSAPrivateCrtKey
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.RSAPublicKeySpec
import java.security.spec.X509EncodedKeySpec
import java.util.Base64
import javax.crypto.Cipher

/**
 * The cryptography the official app uses, ported from the MIT-licensed
 * deepal_sdk (github.com/Sunek0/ha-deepal-alternative):
 *
 *  - email, phone and PIN are RSA-encrypted (PKCS#1 v1.5) with the app's public key;
 *  - each login registers a 1024-bit RSA public key ("pubKey");
 *  - remote commands are signed with the matching private key (SHA256withRSA);
 *  - the per-command serial number arrives encrypted to that key.
 */
object DeepalCrypto {

    /** The app's request-encryption public key (DER/SPKI, base64). */
    private const val REQUEST_ENCRYPTION_PUBLIC_KEY =
        "MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEAkyhr43cBPTJ3jLiYsmbUwUp74cMJIOju5vqVzgtuK63Q99qV6iVT8wN5cXlyMtWI2mfOmhIao/fUN821im69MfOHsWXdqQEo5e9v654GPw+bju0pCphEPtD1I0VcyS34QkAu04urSun2U1q3Dr2OICLVWSnLa+01ioKxkaB0D209zXcls2eFQpvRAWm7xxVsoqzSwqp+neu5quOpn+eO/bW0TxcSQ8VZcDEUvadRTLSR0eOWgRuHIBiD2RGqPIPzKCm5A14q1qhxUZ8U0pmYe0Sx7eMy4RVe2iW7fnjc6pxTUMBkercSL26mevYouuCKqyie+LVQAtGa29RMl/lyiwIDAQAB"

    private const val RSA_PKCS1 = "RSA/ECB/PKCS1Padding"

    /** Encrypt an email, phone number or PIN the way the app does. */
    fun encryptRequestValue(value: String): String {
        val der = Base64.getDecoder().decode(REQUEST_ENCRYPTION_PUBLIC_KEY)
        val key = KeyFactory.getInstance("RSA").generatePublic(X509EncodedKeySpec(der))
        val cipher = Cipher.getInstance(RSA_PKCS1)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        return Base64.getEncoder().encodeToString(cipher.doFinal(value.toByteArray(Charsets.UTF_8)))
    }

    /** A new login keypair: (private key PEM, app "pubKey" body). */
    fun generateLoginKeypair(): Pair<String, String> {
        val gen = KeyPairGenerator.getInstance("RSA")
        gen.initialize(1024)
        val pair = gen.generateKeyPair()
        val privatePem = pem("PRIVATE KEY", pair.private.encoded)
        return privatePem to publicKeyBody(pair.public.encoded)
    }

    /** The app "pubKey" body for a stored private key. */
    fun publicKeyBodyFromPrivate(privatePem: String): String {
        val key = loadPrivateKey(privatePem) as? RSAPrivateCrtKey
            ?: throw DeepalCommandAuthException("The stored signing key is not usable; log in again.")
        val pub = KeyFactory.getInstance("RSA").generatePublic(RSAPublicKeySpec(key.modulus, key.publicExponent))
        return publicKeyBody(pub.encoded)
    }

    /**
     * Sign a command body: keys sorted, "key=value" joined with "&", excluding
     * sign/class/command; booleans lower-case, null as "null". The signature is
     * base64 in 76-character lines each ending with "\n", like Python's
     * base64.encodebytes and the official app.
     */
    fun sign(payload: Map<String, Any?>, privatePem: String): String {
        val data = canonicalString(payload).toByteArray(Charsets.UTF_8)
        val signer = Signature.getInstance("SHA256withRSA")
        signer.initSign(loadPrivateKey(privatePem))
        signer.update(data)
        return mimeLines(Base64.getEncoder().encodeToString(signer.sign()), 76)
    }

    fun canonicalString(payload: Map<String, Any?>): String =
        payload.keys.filter { it !in SIGN_EXCLUDED_KEYS }.sorted().joinToString("&") { key ->
            "$key=${canonicalValue(payload[key])}"
        }

    /** Decrypt the per-command serial number with the login private key. */
    fun decryptSerial(serialData: String, privatePem: String): String {
        val cipherText = Base64.getDecoder().decode(serialData.filterNot { it.isWhitespace() })
        return try {
            val cipher = Cipher.getInstance(RSA_PKCS1)
            cipher.init(Cipher.DECRYPT_MODE, loadPrivateKey(privatePem))
            String(cipher.doFinal(cipherText), Charsets.UTF_8).trim()
        } catch (e: Exception) {
            throw DeepalCommandAuthException("Could not decrypt the vehicle serial number; log in again.")
        }
    }

    fun loadPrivateKey(privatePem: String): PrivateKey {
        val body = privatePem.lineSequence().filterNot { it.startsWith("-----") }.joinToString("")
        return try {
            KeyFactory.getInstance("RSA").generatePrivate(PKCS8EncodedKeySpec(Base64.getDecoder().decode(body)))
        } catch (e: Exception) {
            throw DeepalCommandAuthException("The stored signing key is not usable; log in again.")
        }
    }

    private val SIGN_EXCLUDED_KEYS = setOf("sign", "class", "command")

    private fun canonicalValue(v: Any?): String = when (v) {
        null -> "null"
        is Boolean -> if (v) "true" else "false"
        is Double -> if (v == Math.floor(v) && v.isFinite()) v.toLong().toString() else v.toString()
        else -> v.toString()
    }

    /** Matches Python's "\n".join(PEM lines without armor) + "\n". */
    private fun publicKeyBody(spkiDer: ByteArray): String =
        mimeLines(Base64.getEncoder().encodeToString(spkiDer), 64)

    private fun pem(label: String, der: ByteArray): String =
        "-----BEGIN $label-----\n" + mimeLines(Base64.getEncoder().encodeToString(der), 64) + "-----END $label-----\n"

    private fun mimeLines(b64: String, width: Int): String =
        b64.chunked(width).joinToString("") { "$it\n" }
}
