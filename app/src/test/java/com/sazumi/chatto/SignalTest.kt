package com.sazumi.chatto

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.signal.libsignal.protocol.IdentityKeyPair
import org.signal.libsignal.protocol.message.CiphertextMessage
import org.signal.libsignal.protocol.state.SignalProtocolStore
import org.signal.libsignal.protocol.state.impl.InMemorySignalProtocolStore
import org.signal.libsignal.protocol.util.KeyHelper

class SignalTest {
    private val sazumi_ana = "11111111-1111-4111-8111-111111111111"
    private val sazumi_budi = "22222222-2222-4222-8222-222222222222"
    private val sazumi_ana_store = newStore()
    private val sazumi_budi_store = newStore()

    private fun newStore(): SignalProtocolStore =
        InMemorySignalProtocolStore(IdentityKeyPair.generate(), KeyHelper.generateRegistrationId(false))

    private fun connect(sazumi_with_once: Boolean = true) {
        Signal.makeSigned(sazumi_budi_store, 1)
        val sazumi_public = Signal.bundle(sazumi_budi_store, 1, Signal.makeOnce(sazumi_budi_store, 1, 3))
        val sazumi_once = if (sazumi_with_once) sazumi_public.sazumi_many!!.first() else null
        val sazumi_text = sazumi_json.encodeToString(
            KeyBundle.serializer(), sazumi_public.copy(sazumi_many = null, sazumi_once = sazumi_once),
        )
        Signal.openSession(sazumi_ana_store, sazumi_ana, sazumi_budi, sazumi_json.decodeFromString(KeyBundle.serializer(), sazumi_text))
    }

    private fun toBudi(sazumi_text: String) = Signal.lock(sazumi_ana_store, sazumi_ana, sazumi_budi, sazumi_text)

    private fun toAna(sazumi_text: String) = Signal.lock(sazumi_budi_store, sazumi_budi, sazumi_ana, sazumi_text)

    private fun atBudi(sazumi_locked: LockedText) =
        Signal.unlock(sazumi_budi_store, sazumi_budi, sazumi_ana, sazumi_locked.sazumi_kind, sazumi_locked.sazumi_body)

    private fun atAna(sazumi_locked: LockedText) =
        Signal.unlock(sazumi_ana_store, sazumi_ana, sazumi_budi, sazumi_locked.sazumi_kind, sazumi_locked.sazumi_body)

    @Test
    fun twoPeopleExchangeMessages() {
        connect()
        val sazumi_first = toBudi("Halo Budi 🐱")
        assertEquals(CiphertextMessage.PREKEY_TYPE, sazumi_first.sazumi_kind)
        assertFalse(String(toBytes(sazumi_first.sazumi_body), Charsets.ISO_8859_1).contains("Halo"))
        assertEquals("Halo Budi 🐱", atBudi(sazumi_first))
        assertEquals("Halo Ana", atAna(toAna("Halo Ana")))
        val sazumi_next = toBudi("Apa kabar?")
        assertEquals(CiphertextMessage.WHISPER_TYPE, sazumi_next.sazumi_kind)
        assertEquals("Apa kabar?", atBudi(sazumi_next))
    }

    @Test
    fun sessionOpensWithoutOneTimeKey() {
        connect(false)
        assertEquals("Halo", atBudi(toBudi("Halo")))
    }

    @Test
    fun lateMessagesStillOpen() {
        connect()
        val sazumi_all = listOf("satu", "dua", "tiga").map(::toBudi)
        assertEquals(listOf("tiga", "satu", "dua"), listOf(2, 0, 1).map { atBudi(sazumi_all[it]) })
    }

    @Test
    fun repeatedMessageIsIgnored() {
        connect()
        val sazumi_first = toBudi("sekali")
        assertEquals("sekali", atBudi(sazumi_first))
        assertNull(atBudi(sazumi_first))
        atAna(toAna("balas"))
        val sazumi_next = toBudi("lagi")
        assertEquals("lagi", atBudi(sazumi_next))
        assertNull(atBudi(sazumi_next))
    }

    @Test
    fun changedMessageFails() {
        connect()
        atBudi(toBudi("buka"))
        atAna(toAna("balas"))
        val sazumi_locked = toBudi("rahasia")
        val sazumi_bytes = toBytes(sazumi_locked.sazumi_body)
        sazumi_bytes[sazumi_bytes.size / 2] = (sazumi_bytes[sazumi_bytes.size / 2].toInt() xor 1).toByte()
        assertThrows(SignalFailure::class.java) { atBudi(LockedText(sazumi_locked.sazumi_kind, toText(sazumi_bytes))) }
        assertEquals("rahasia", atBudi(sazumi_locked))
    }

    @Test
    fun securityCodeMatchesOnBothPhones() {
        val sazumi_ana_key = sazumi_ana_store.identityKeyPair.publicKey
        val sazumi_budi_key = sazumi_budi_store.identityKeyPair.publicKey
        val sazumi_first = Signal.code(sazumi_ana, sazumi_ana_key, sazumi_budi, sazumi_budi_key)
        val sazumi_second = Signal.code(sazumi_budi, sazumi_budi_key, sazumi_ana, sazumi_ana_key)
        assertEquals(60, sazumi_first.displayableFingerprint.displayText.length)
        assertEquals(sazumi_first.displayableFingerprint.displayText, sazumi_second.displayableFingerprint.displayText)
        assertTrue(sazumi_first.scannableFingerprint.compareTo(sazumi_second.scannableFingerprint.serialized))
        val sazumi_other = Signal.code(sazumi_budi, newStore().identityKeyPair.publicKey, sazumi_ana, sazumi_ana_key)
        assertFalse(sazumi_first.scannableFingerprint.compareTo(sazumi_other.scannableFingerprint.serialized))
    }

    @Test
    fun payloadSurvivesTheTrip() {
        connect()
        val (sazumi_info, sazumi_sealed) = SealedFile.lock(ByteArray(5000) { it.toByte() }, "$sazumi_ana/chat/$sazumi_budi")
        val sazumi_payload = Payload(sazumi_budi, "photo", "", 123, "", sazumi_info, sazumi_width = 40, sazumi_height = 30)
        val sazumi_opened = decode(atBudi(toBudi(encode(sazumi_payload)))!!)!!
        assertEquals(sazumi_payload, sazumi_opened)
        assertArrayEquals(ByteArray(5000) { it.toByte() }, SealedFile.unlock(sazumi_opened.sazumi_file!!, sazumi_sealed))
    }
}
