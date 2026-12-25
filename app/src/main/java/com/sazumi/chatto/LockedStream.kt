package com.sazumi.chatto

import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.security.GeneralSecurityException
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

private const val sazumi_chunk = 1_048_576
private const val sazumi_tag = 16
private const val sazumi_salt_size = 16
private const val sazumi_prefix_size = 7
private val sazumi_magic = "CHATTO01".toByteArray()

private fun passwordKey(sazumi_password: String, sazumi_salt: ByteArray): SecretKeySpec {
    val sazumi_spec = PBEKeySpec(sazumi_password.toCharArray(), sazumi_salt, 600_000, 256)
    val sazumi_factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
    return SecretKeySpec(sazumi_factory.generateSecret(sazumi_spec).encoded, "AES").also { sazumi_spec.clearPassword() }
}

private fun chunkCipher(
    sazumi_mode: Int,
    sazumi_key: SecretKeySpec,
    sazumi_header: ByteArray,
    sazumi_number: Int,
    sazumi_last: Boolean,
): Cipher {
    val sazumi_place = ByteBuffer.allocate(5)
        .putInt(sazumi_number)
        .put((if (sazumi_last) 1 else 0).toByte())
        .array()
    val sazumi_nonce = sazumi_header.copyOfRange(sazumi_header.size - sazumi_prefix_size, sazumi_header.size) + sazumi_place
    val sazumi_cipher = Cipher.getInstance("AES/GCM/NoPadding")
    sazumi_cipher.init(sazumi_mode, sazumi_key, GCMParameterSpec(128, sazumi_nonce))
    sazumi_cipher.updateAAD(sazumi_header)
    sazumi_cipher.updateAAD(sazumi_place)
    return sazumi_cipher
}

class LockedOutput(private val sazumi_out: OutputStream, sazumi_password: String) : OutputStream() {
    private val sazumi_header: ByteArray
    private val sazumi_key: SecretKeySpec
    private val sazumi_buffer = ByteArray(sazumi_chunk)
    private var sazumi_filled = 0
    private var sazumi_number = 0
    private var sazumi_closed = false

    init {
        val sazumi_random = ByteArray(sazumi_salt_size + sazumi_prefix_size).also { SecureRandom().nextBytes(it) }
        sazumi_header = sazumi_magic + sazumi_random
        sazumi_key = passwordKey(sazumi_password, sazumi_random.copyOf(sazumi_salt_size))
        sazumi_out.write(sazumi_header)
    }

    override fun write(sazumi_byte: Int) = write(byteArrayOf(sazumi_byte.toByte()), 0, 1)

    override fun write(sazumi_bytes: ByteArray, sazumi_from: Int, sazumi_count: Int) {
        var sazumi_at = sazumi_from
        val sazumi_end = sazumi_from + sazumi_count
        while (sazumi_at < sazumi_end) {
            if (sazumi_filled == sazumi_chunk) writeChunk(false)
            val sazumi_part = minOf(sazumi_end - sazumi_at, sazumi_chunk - sazumi_filled)
            System.arraycopy(sazumi_bytes, sazumi_at, sazumi_buffer, sazumi_filled, sazumi_part)
            sazumi_filled += sazumi_part
            sazumi_at += sazumi_part
        }
    }

    private fun writeChunk(sazumi_last: Boolean) {
        val sazumi_cipher = chunkCipher(Cipher.ENCRYPT_MODE, sazumi_key, sazumi_header, sazumi_number, sazumi_last)
        sazumi_out.write(sazumi_cipher.doFinal(sazumi_buffer, 0, sazumi_filled))
        sazumi_number = Math.addExact(sazumi_number, 1)
        sazumi_filled = 0
    }

    fun finish() {
        if (sazumi_closed) return
        sazumi_closed = true
        writeChunk(true)
        sazumi_out.flush()
    }
}

class LockedInput(private val sazumi_in: InputStream, sazumi_password: String) : InputStream() {
    private val sazumi_header = readUpTo(sazumi_magic.size + sazumi_salt_size + sazumi_prefix_size)
    private val sazumi_key: SecretKeySpec
    private var sazumi_plain = ByteArray(0)
    private var sazumi_at = 0
    private var sazumi_number = 0
    private var sazumi_done = false
    private var sazumi_next: ByteArray

    init {
        if (sazumi_header.size != sazumi_magic.size + sazumi_salt_size + sazumi_prefix_size ||
            !sazumi_header.copyOf(sazumi_magic.size).contentEquals(sazumi_magic)
        ) {
            throw IOException("This is not a Chatto backup")
        }
        sazumi_key = passwordKey(
            sazumi_password,
            sazumi_header.copyOfRange(sazumi_magic.size, sazumi_magic.size + sazumi_salt_size),
        )
        sazumi_next = readUpTo(sazumi_chunk + sazumi_tag)
    }

    override fun read(): Int {
        val sazumi_one = ByteArray(1)
        return if (read(sazumi_one, 0, 1) < 0) -1 else sazumi_one[0].toInt() and 0xff
    }

    override fun read(sazumi_bytes: ByteArray, sazumi_from: Int, sazumi_count: Int): Int {
        if (sazumi_count == 0) return 0
        while (sazumi_at == sazumi_plain.size) {
            if (sazumi_done) return -1
            openChunk()
        }
        val sazumi_part = minOf(sazumi_count, sazumi_plain.size - sazumi_at)
        System.arraycopy(sazumi_plain, sazumi_at, sazumi_bytes, sazumi_from, sazumi_part)
        sazumi_at += sazumi_part
        return sazumi_part
    }

    private fun openChunk() {
        val sazumi_sealed = sazumi_next
        sazumi_next = if (sazumi_sealed.size == sazumi_chunk + sazumi_tag) readUpTo(sazumi_chunk + sazumi_tag) else ByteArray(0)
        val sazumi_last = sazumi_next.isEmpty()
        try {
            sazumi_plain = chunkCipher(Cipher.DECRYPT_MODE, sazumi_key, sazumi_header, sazumi_number, sazumi_last).doFinal(sazumi_sealed)
        } catch (sazumi_error: GeneralSecurityException) {
            throw IOException("Wrong password or damaged file", sazumi_error)
        }
        sazumi_number++
        sazumi_at = 0
        sazumi_done = sazumi_last
    }

    private fun readUpTo(sazumi_size: Int): ByteArray {
        val sazumi_bytes = ByteArray(sazumi_size)
        var sazumi_filled = 0
        while (sazumi_filled < sazumi_size) {
            val sazumi_part = sazumi_in.read(sazumi_bytes, sazumi_filled, sazumi_size - sazumi_filled)
            if (sazumi_part < 0) break
            sazumi_filled += sazumi_part
        }
        return if (sazumi_filled == sazumi_size) sazumi_bytes else sazumi_bytes.copyOf(sazumi_filled)
    }
}
