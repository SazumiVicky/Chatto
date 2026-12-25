package com.sazumi.chatto

import java.io.IOException
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

fun toText(sazumi_bytes: ByteArray): String = Base64.getEncoder().encodeToString(sazumi_bytes)

fun toBytes(sazumi_text: String): ByteArray = Base64.getDecoder().decode(sazumi_text)

object SealedFile {
    fun lock(sazumi_plain: ByteArray, sazumi_path: String): Pair<SealedInfo, ByteArray> {
        val sazumi_random = SecureRandom()
        val sazumi_key = ByteArray(32).also { sazumi_random.nextBytes(it) }
        val sazumi_nonce = ByteArray(12).also { sazumi_random.nextBytes(it) }
        val sazumi_cipher = Cipher.getInstance("AES/GCM/NoPadding")
        sazumi_cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(sazumi_key, "AES"), GCMParameterSpec(128, sazumi_nonce))
        val sazumi_sealed = sazumi_cipher.doFinal(sazumi_plain)
        val sazumi_info = SealedInfo(
            sazumi_path, toText(sazumi_key), toText(sazumi_nonce), toText(hash(sazumi_sealed)), sazumi_sealed.size,
        )
        return sazumi_info to sazumi_sealed
    }

    fun matches(sazumi_info: SealedInfo, sazumi_sealed: ByteArray) =
        runCatching { MessageDigest.isEqual(hash(sazumi_sealed), toBytes(sazumi_info.sazumi_hash)) }.getOrDefault(false)

    fun unlock(sazumi_info: SealedInfo, sazumi_sealed: ByteArray): ByteArray {
        if (!matches(sazumi_info, sazumi_sealed)) throw IOException("The file was changed")
        val sazumi_cipher = Cipher.getInstance("AES/GCM/NoPadding")
        sazumi_cipher.init(
            Cipher.DECRYPT_MODE,
            SecretKeySpec(toBytes(sazumi_info.sazumi_key), "AES"),
            GCMParameterSpec(128, toBytes(sazumi_info.sazumi_nonce)),
        )
        return sazumi_cipher.doFinal(sazumi_sealed)
    }

    private fun hash(sazumi_bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(sazumi_bytes)
}
