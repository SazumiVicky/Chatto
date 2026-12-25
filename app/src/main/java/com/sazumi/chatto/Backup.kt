package com.sazumi.chatto

import kotlinx.serialization.Serializable
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

@Serializable
data class BackupPart(
    val sazumi_owner: String = "",
    val sazumi_people: List<Person> = emptyList(),
    val sazumi_chats: List<Chat> = emptyList(),
    val sazumi_messages: List<Message> = emptyList(),
    val sazumi_loves: List<Love> = emptyList(),
    val sazumi_ticks: List<Tick> = emptyList(),
    val sazumi_requests: Map<String, String> = emptyMap(),
)

object Backup {
    private const val sazumi_end = 0
    private const val sazumi_part_mark = 1
    private const val sazumi_file_mark = 2

    fun write(
        sazumi_dao: ChattoDao,
        sazumi_me: String,
        sazumi_folder: File,
        sazumi_stream: OutputStream,
        sazumi_password: String,
    ) = seal(sazumi_stream, sazumi_password) { sazumi_out ->
        val sazumi_chats = sazumi_dao.chats()
        val sazumi_names = sazumi_chats.mapNotNullTo(HashSet()) { decodeInfo(it.sazumi_photo)?.sazumi_name }
        val sazumi_people = sazumi_dao.people()
        val sazumi_requests = sazumi_people.filter { it.sazumi_state == Person.sazumi_sent || it.sazumi_state == Person.sazumi_asking }
            .mapNotNull { sazumi_person ->
                sazumi_dao.setting("request:${sazumi_person.sazumi_id}")?.let { sazumi_person.sazumi_id to it }
            }.toMap()
        writePart(sazumi_out, BackupPart(sazumi_me, sazumi_people, sazumi_chats, sazumi_requests = sazumi_requests))
        var sazumi_skip = 0
        while (true) {
            val sazumi_messages = sazumi_dao.messagePage(500, sazumi_skip)
            if (sazumi_messages.isEmpty()) break
            val sazumi_kept = sazumi_messages.filter { !it.sazumi_once }
            sazumi_kept.mapNotNullTo(sazumi_names) { decodeInfo(it.sazumi_file)?.sazumi_name }
            writePart(sazumi_out, BackupPart(sazumi_me, sazumi_messages = sazumi_kept))
            sazumi_skip += sazumi_messages.size
        }
        sazumi_dao.loves().chunked(2000).forEach { writePart(sazumi_out, BackupPart(sazumi_me, sazumi_loves = it)) }
        sazumi_dao.allTicks().chunked(2000).forEach { writePart(sazumi_out, BackupPart(sazumi_me, sazumi_ticks = it)) }
        sazumi_names.map { File(sazumi_folder, it) }.filter { it.exists() }.forEach { writeFile(sazumi_out, it.name, it.readBytes()) }
    }

    fun seal(sazumi_stream: OutputStream, sazumi_password: String, sazumi_fill: (DataOutputStream) -> Unit) {
        val sazumi_locked = LockedOutput(BufferedOutputStream(sazumi_stream), sazumi_password)
        val sazumi_out = DataOutputStream(sazumi_locked)
        sazumi_fill(sazumi_out)
        sazumi_out.writeByte(sazumi_end)
        sazumi_locked.finish()
    }

    fun writePart(sazumi_out: DataOutputStream, sazumi_part: BackupPart) {
        val sazumi_bytes = sazumi_json.encodeToString(BackupPart.serializer(), sazumi_part).toByteArray()
        sazumi_out.writeByte(sazumi_part_mark)
        sazumi_out.writeInt(sazumi_bytes.size)
        sazumi_out.write(sazumi_bytes)
    }

    fun writeFile(sazumi_out: DataOutputStream, sazumi_name: String, sazumi_bytes: ByteArray) {
        sazumi_out.writeByte(sazumi_file_mark)
        sazumi_out.writeUTF(sazumi_name)
        sazumi_out.writeInt(sazumi_bytes.size)
        sazumi_out.write(sazumi_bytes)
    }

    fun read(sazumi_me: String, sazumi_draft: File, sazumi_stream: InputStream, sazumi_password: String): List<BackupPart> {
        sazumi_draft.deleteRecursively()
        sazumi_draft.mkdirs()
        val sazumi_in = DataInputStream(LockedInput(sazumi_stream, sazumi_password))
        val sazumi_parts = ArrayList<BackupPart>()
        while (true) {
            when (sazumi_in.readByte().toInt()) {
                sazumi_end -> {
                    if (sazumi_in.read() != -1) throw IOException("Damaged file")
                    return sazumi_parts
                }
                sazumi_part_mark -> {
                    val sazumi_text = readBlock(sazumi_in).decodeToString()
                    val sazumi_part = sazumi_json.decodeFromString(BackupPart.serializer(), sazumi_text)
                    if (sazumi_part.sazumi_owner != sazumi_me) throw OtherAccount()
                    sazumi_parts += sazumi_part
                }
                sazumi_file_mark -> {
                    val sazumi_name = sazumi_in.readUTF()
                    if (!isUuid(sazumi_name)) throw IOException("Damaged file")
                    File(sazumi_draft, sazumi_name).writeBytes(readBlock(sazumi_in))
                }
                else -> throw IOException("Damaged file")
            }
        }
    }

    private fun readBlock(sazumi_in: DataInputStream): ByteArray {
        val sazumi_size = sazumi_in.readInt()
        if (sazumi_size !in 0..67_108_864) throw IOException("Damaged file")
        return ByteArray(sazumi_size).also { sazumi_in.readFully(it) }
    }

    fun merge(sazumi_dao: ChattoDao, sazumi_part: BackupPart, sazumi_waiting: (Message) -> Unit) {
        sazumi_part.sazumi_people.forEach { sazumi_person ->
            val sazumi_current = sazumi_dao.person(sazumi_person.sazumi_id)
            if (sazumi_current == null || sazumi_current.sazumi_state == Person.sazumi_known) {
                sazumi_part.sazumi_requests[sazumi_person.sazumi_id]?.takeIf(::isUuid)?.let {
                    sazumi_dao.putSetting(Setting("request:${sazumi_person.sazumi_id}", it))
                }
            }
            if (sazumi_dao.addPerson(sazumi_person.copy(sazumi_verified = false, sazumi_official = false)) < 0) {
                sazumi_dao.person(sazumi_person.sazumi_id)?.let {
                    sazumi_dao.updatePerson(
                        it.copy(
                            sazumi_state = if (it.sazumi_state == Person.sazumi_known) sazumi_person.sazumi_state else it.sazumi_state,
                            sazumi_close = it.sazumi_close || sazumi_person.sazumi_close,
                        )
                    )
                }
            }
        }
        sazumi_part.sazumi_chats.forEach { sazumi_dao.addChat(it) }
        sazumi_part.sazumi_ticks.forEach { sazumi_dao.addTick(it) }
        sazumi_part.sazumi_loves.forEach { sazumi_dao.addLove(it) }
        sazumi_part.sazumi_messages.forEach {
            if (sazumi_dao.addMessage(it) >= 0 && it.sazumi_status == Status.sazumi_waiting) sazumi_waiting(it)
        }
    }
}

class OtherAccount : IOException()
