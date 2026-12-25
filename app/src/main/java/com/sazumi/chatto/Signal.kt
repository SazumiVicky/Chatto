package com.sazumi.chatto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import org.signal.libsignal.protocol.DuplicateMessageException
import org.signal.libsignal.protocol.IdentityKey
import org.signal.libsignal.protocol.IdentityKeyPair
import org.signal.libsignal.protocol.InvalidKeyIdException
import org.signal.libsignal.protocol.NoSessionException
import org.signal.libsignal.protocol.ReusedBaseKeyException
import org.signal.libsignal.protocol.SessionBuilder
import org.signal.libsignal.protocol.SessionCipher
import org.signal.libsignal.protocol.SignalProtocolAddress
import org.signal.libsignal.protocol.ecc.ECKeyPair
import org.signal.libsignal.protocol.ecc.ECPublicKey
import org.signal.libsignal.protocol.fingerprint.Fingerprint
import org.signal.libsignal.protocol.fingerprint.NumericFingerprintGenerator
import org.signal.libsignal.protocol.groups.state.SenderKeyRecord
import org.signal.libsignal.protocol.kem.KEMKeyPair
import org.signal.libsignal.protocol.kem.KEMKeyType
import org.signal.libsignal.protocol.kem.KEMPublicKey
import org.signal.libsignal.protocol.message.CiphertextMessage
import org.signal.libsignal.protocol.message.PreKeySignalMessage
import org.signal.libsignal.protocol.message.SignalMessage
import org.signal.libsignal.protocol.state.IdentityKeyStore
import org.signal.libsignal.protocol.state.KyberPreKeyRecord
import org.signal.libsignal.protocol.state.PreKeyBundle
import org.signal.libsignal.protocol.state.PreKeyRecord
import org.signal.libsignal.protocol.state.SessionRecord
import org.signal.libsignal.protocol.state.SignalProtocolStore
import org.signal.libsignal.protocol.state.SignedPreKeyRecord
import java.util.UUID

@Serializable
data class OneTimeKey(@SerialName("id") val sazumi_id: Int, @SerialName("key") val sazumi_key: String)

@Serializable
data class KeyBundle(
    @SerialName("registration_id") val sazumi_registration: Int,
    @SerialName("identity_key") val sazumi_identity: String,
    @SerialName("signed_id") val sazumi_signed_id: Int,
    @SerialName("signed_key") val sazumi_signed: String,
    @SerialName("signed_signature") val sazumi_signed_signature: String,
    @SerialName("kyber_id") val sazumi_kyber_id: Int,
    @SerialName("kyber_key") val sazumi_kyber: String,
    @SerialName("kyber_signature") val sazumi_kyber_signature: String,
    @SerialName("one_time_keys") val sazumi_many: List<OneTimeKey>? = null,
    @SerialName("one_time_key") val sazumi_once: OneTimeKey? = null,
)

class LockedText(val sazumi_kind: Int, val sazumi_body: String)

class SignalFailure(sazumi_cause: Throwable) : RuntimeException(sazumi_cause)

object Signal {
    fun address(sazumi_person: String) = SignalProtocolAddress(sazumi_person, 1)

    fun makeSigned(sazumi_store: SignalProtocolStore, sazumi_id: Int) {
        val sazumi_private = sazumi_store.identityKeyPair.privateKey
        val sazumi_now = System.currentTimeMillis()
        val sazumi_signed = ECKeyPair.generate()
        sazumi_store.storeSignedPreKey(
            sazumi_id,
            SignedPreKeyRecord(
                sazumi_id, sazumi_now, sazumi_signed, sazumi_private.calculateSignature(sazumi_signed.publicKey.serialize()),
            ),
        )
        val sazumi_kyber = KEMKeyPair.generate(KEMKeyType.KYBER_1024)
        sazumi_store.storeKyberPreKey(
            sazumi_id,
            KyberPreKeyRecord(
                sazumi_id, sazumi_now, sazumi_kyber, sazumi_private.calculateSignature(sazumi_kyber.publicKey.serialize()),
            ),
        )
    }

    fun makeOnce(sazumi_store: SignalProtocolStore, sazumi_first: Int, sazumi_count: Int): List<OneTimeKey> =
        (sazumi_first until sazumi_first + sazumi_count).map { sazumi_id ->
            val sazumi_pair = ECKeyPair.generate()
            sazumi_store.storePreKey(sazumi_id, PreKeyRecord(sazumi_id, sazumi_pair))
            OneTimeKey(sazumi_id, toText(sazumi_pair.publicKey.serialize()))
        }

    fun bundle(sazumi_store: SignalProtocolStore, sazumi_id: Int, sazumi_many: List<OneTimeKey>): KeyBundle {
        val sazumi_signed = sazumi_store.loadSignedPreKey(sazumi_id)
        val sazumi_kyber = sazumi_store.loadKyberPreKey(sazumi_id)
        return KeyBundle(
            sazumi_store.localRegistrationId,
            toText(sazumi_store.identityKeyPair.publicKey.serialize()),
            sazumi_id,
            toText(sazumi_signed.keyPair.publicKey.serialize()),
            toText(sazumi_signed.signature),
            sazumi_id,
            toText(sazumi_kyber.keyPair.publicKey.serialize()),
            toText(sazumi_kyber.signature),
            sazumi_many,
        )
    }

    fun openSession(sazumi_store: SignalProtocolStore, sazumi_me: String, sazumi_person: String, sazumi_bundle: KeyBundle) {
        try {
            SessionBuilder(sazumi_store, address(sazumi_person), address(sazumi_me)).process(
                PreKeyBundle(
                    sazumi_bundle.sazumi_registration,
                    1,
                    sazumi_bundle.sazumi_once?.sazumi_id ?: PreKeyBundle.NULL_PRE_KEY_ID,
                    sazumi_bundle.sazumi_once?.let { ECPublicKey(toBytes(it.sazumi_key)) },
                    sazumi_bundle.sazumi_signed_id,
                    ECPublicKey(toBytes(sazumi_bundle.sazumi_signed)),
                    toBytes(sazumi_bundle.sazumi_signed_signature),
                    IdentityKey(toBytes(sazumi_bundle.sazumi_identity)),
                    sazumi_bundle.sazumi_kyber_id,
                    KEMPublicKey(toBytes(sazumi_bundle.sazumi_kyber)),
                    toBytes(sazumi_bundle.sazumi_kyber_signature),
                )
            )
        } catch (sazumi_error: Exception) {
            throw SignalFailure(sazumi_error)
        }
    }

    fun lock(sazumi_store: SignalProtocolStore, sazumi_me: String, sazumi_person: String, sazumi_text: String): LockedText {
        val sazumi_message = SessionCipher(sazumi_store, address(sazumi_me), address(sazumi_person)).encrypt(sazumi_text.toByteArray())
        return LockedText(sazumi_message.type, toText(sazumi_message.serialize()))
    }

    fun unlock(
        sazumi_store: SignalProtocolStore,
        sazumi_me: String,
        sazumi_person: String,
        sazumi_kind: Int,
        sazumi_body: String,
    ): String? {
        val sazumi_cipher = SessionCipher(sazumi_store, address(sazumi_me), address(sazumi_person))
        return try {
            val sazumi_bytes = toBytes(sazumi_body)
            when (sazumi_kind) {
                CiphertextMessage.PREKEY_TYPE -> sazumi_cipher.decrypt(PreKeySignalMessage(sazumi_bytes))
                CiphertextMessage.WHISPER_TYPE -> sazumi_cipher.decrypt(SignalMessage(sazumi_bytes))
                else -> return null
            }.decodeToString()
        } catch (sazumi_error: DuplicateMessageException) {
            null
        } catch (sazumi_error: Exception) {
            throw SignalFailure(sazumi_error)
        }
    }

    fun code(sazumi_me: String, sazumi_mine: IdentityKey, sazumi_person: String, sazumi_theirs: IdentityKey): Fingerprint =
        NumericFingerprintGenerator(5200)
            .createFor(2, sazumi_me.toByteArray(), sazumi_mine, sazumi_person.toByteArray(), sazumi_theirs)
}

class RoomStore(
    private val sazumi_dao: ChattoDao,
    private val sazumi_changed: (String) -> Unit,
) : SignalProtocolStore {
    override fun getIdentityKeyPair() = IdentityKeyPair(toBytes(sazumi_dao.setting("identity")!!))

    override fun getLocalRegistrationId() = sazumi_dao.setting("registration")!!.toInt()

    override fun saveIdentity(sazumi_address: SignalProtocolAddress, sazumi_key: IdentityKey): IdentityKeyStore.IdentityChange {
        val sazumi_old = sazumi_dao.identity(sazumi_address.name)
        val sazumi_new = sazumi_key.serialize()
        if (sazumi_old != null && sazumi_old.sazumi_key.contentEquals(sazumi_new)) {
            return IdentityKeyStore.IdentityChange.NEW_OR_UNCHANGED
        }
        sazumi_dao.putIdentity(SignalIdentity(sazumi_address.name, sazumi_new))
        if (sazumi_old == null) return IdentityKeyStore.IdentityChange.NEW_OR_UNCHANGED
        sazumi_changed(sazumi_address.name)
        return IdentityKeyStore.IdentityChange.REPLACED_EXISTING
    }

    override fun isTrustedIdentity(
        sazumi_address: SignalProtocolAddress,
        sazumi_key: IdentityKey,
        sazumi_direction: IdentityKeyStore.Direction,
    ) = true

    override fun getIdentity(sazumi_address: SignalProtocolAddress): IdentityKey? =
        sazumi_dao.identity(sazumi_address.name)?.let { IdentityKey(it.sazumi_key) }

    override fun loadPreKey(sazumi_id: Int) =
        PreKeyRecord(sazumi_dao.key("once", sazumi_id)?.sazumi_record ?: throw InvalidKeyIdException("once"))

    override fun storePreKey(sazumi_id: Int, sazumi_record: PreKeyRecord) =
        sazumi_dao.putKey(SignalKey("once", sazumi_id, sazumi_record.serialize(), System.currentTimeMillis()))

    override fun containsPreKey(sazumi_id: Int) = sazumi_dao.key("once", sazumi_id) != null

    override fun removePreKey(sazumi_id: Int) = sazumi_dao.dropKey("once", sazumi_id)

    override fun loadSignedPreKey(sazumi_id: Int) =
        SignedPreKeyRecord(sazumi_dao.key("signed", sazumi_id)?.sazumi_record ?: throw InvalidKeyIdException("signed"))

    override fun loadSignedPreKeys(): List<SignedPreKeyRecord> =
        sazumi_dao.keys("signed").map { SignedPreKeyRecord(it.sazumi_record) }

    override fun storeSignedPreKey(sazumi_id: Int, sazumi_record: SignedPreKeyRecord) =
        sazumi_dao.putKey(SignalKey("signed", sazumi_id, sazumi_record.serialize(), System.currentTimeMillis()))

    override fun containsSignedPreKey(sazumi_id: Int) = sazumi_dao.key("signed", sazumi_id) != null

    override fun removeSignedPreKey(sazumi_id: Int) = sazumi_dao.dropKey("signed", sazumi_id)

    override fun loadKyberPreKey(sazumi_id: Int) =
        KyberPreKeyRecord(sazumi_dao.key("kyber", sazumi_id)?.sazumi_record ?: throw InvalidKeyIdException("kyber"))

    override fun loadKyberPreKeys(): List<KyberPreKeyRecord> =
        sazumi_dao.keys("kyber").map { KyberPreKeyRecord(it.sazumi_record) }

    override fun storeKyberPreKey(sazumi_id: Int, sazumi_record: KyberPreKeyRecord) =
        sazumi_dao.putKey(SignalKey("kyber", sazumi_id, sazumi_record.serialize(), System.currentTimeMillis()))

    override fun containsKyberPreKey(sazumi_id: Int) = sazumi_dao.key("kyber", sazumi_id) != null

    override fun markKyberPreKeyUsed(sazumi_kyber: Int, sazumi_signed: Int, sazumi_base: ECPublicKey) {
        val sazumi_mark = "$sazumi_kyber:$sazumi_signed:${toText(sazumi_base.serialize())}"
        if (sazumi_dao.addBase(SignalBase(sazumi_mark, System.currentTimeMillis())) < 0) throw ReusedBaseKeyException()
    }

    override fun loadSession(sazumi_address: SignalProtocolAddress) =
        sazumi_dao.session(sazumi_address.name)?.let { SessionRecord(it.sazumi_record) } ?: SessionRecord()

    override fun loadExistingSessions(sazumi_addresses: List<SignalProtocolAddress>): List<SessionRecord> =
        sazumi_addresses.map {
            SessionRecord(sazumi_dao.session(it.name)?.sazumi_record ?: throw NoSessionException(it, "No session"))
        }

    override fun getSubDeviceSessions(sazumi_name: String): List<Int> = emptyList()

    override fun storeSession(sazumi_address: SignalProtocolAddress, sazumi_record: SessionRecord) =
        sazumi_dao.putSession(SignalSession(sazumi_address.name, sazumi_record.serialize()))

    override fun containsSession(sazumi_address: SignalProtocolAddress) = sazumi_dao.session(sazumi_address.name) != null

    override fun deleteSession(sazumi_address: SignalProtocolAddress) = sazumi_dao.dropSession(sazumi_address.name)

    override fun deleteAllSessions(sazumi_name: String) = sazumi_dao.dropSession(sazumi_name)

    override fun storeSenderKey(sazumi_sender: SignalProtocolAddress, sazumi_id: UUID, sazumi_record: SenderKeyRecord) {
        throw UnsupportedOperationException()
    }

    override fun loadSenderKey(sazumi_sender: SignalProtocolAddress, sazumi_id: UUID): SenderKeyRecord? = null
}
