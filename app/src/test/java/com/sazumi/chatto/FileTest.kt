package com.sazumi.chatto

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException

class FileTest {
    @get:Rule
    val sazumi_folder = TemporaryFolder()

    private val sazumi_me = "11111111-1111-4111-8111-111111111111"
    private val sazumi_friend = "22222222-2222-4222-8222-222222222222"
    private val sazumi_file = "33333333-3333-4333-8333-333333333333"
    private val sazumi_photo = ByteArray(2_500_000) { (it * 31).toByte() }
    private val sazumi_part = BackupPart(
        sazumi_me,
        listOf(Person(sazumi_friend, "budi", "Budi", sazumi_state = Person.sazumi_friend)),
        listOf(Chat(sazumi_friend, sazumi_at = 5)),
        listOf(Message(sazumi_file, sazumi_friend, sazumi_me, "text", "Halo 🐱", sazumi_at = 9, sazumi_status = 3)),
    )

    private fun makeBackup(sazumi_password: String): ByteArray {
        val sazumi_out = ByteArrayOutputStream()
        Backup.seal(sazumi_out, sazumi_password) {
            Backup.writePart(it, sazumi_part)
            Backup.writeFile(it, sazumi_file, sazumi_photo)
        }
        return sazumi_out.toByteArray()
    }

    private fun open(sazumi_bytes: ByteArray, sazumi_password: String, sazumi_owner: String = sazumi_me) =
        Backup.read(sazumi_owner, File(sazumi_folder.root, "draft"), ByteArrayInputStream(sazumi_bytes), sazumi_password)

    @Test
    fun backupOpensWithTheRightPassword() {
        assertEquals(listOf(sazumi_part), open(makeBackup("kucing-manis"), "kucing-manis"))
        assertArrayEquals(sazumi_photo, File(sazumi_folder.root, "draft/$sazumi_file").readBytes())
    }

    @Test
    fun backupRefusesTheWrongPassword() {
        val sazumi_bytes = makeBackup("kucing-manis")
        assertThrows(IOException::class.java) { open(sazumi_bytes, "kucing-galak") }
    }

    @Test
    fun backupRefusesACutFile() {
        val sazumi_bytes = makeBackup("kucing-manis")
        val sazumi_block = 1_048_576 + 16
        listOf(10, 31, 31 + sazumi_block, 31 + 2 * sazumi_block, sazumi_bytes.size - 1).forEach {
            assertThrows(IOException::class.java) { open(sazumi_bytes.copyOf(it), "kucing-manis") }
        }
    }

    @Test
    fun backupRefusesAChangedFile() {
        val sazumi_bytes = makeBackup("kucing-manis")
        sazumi_bytes[sazumi_bytes.size / 2] = (sazumi_bytes[sazumi_bytes.size / 2].toInt() xor 1).toByte()
        assertThrows(IOException::class.java) { open(sazumi_bytes, "kucing-manis") }
    }

    @Test
    fun backupRefusesAnotherAccount() {
        val sazumi_bytes = makeBackup("kucing-manis")
        assertThrows(OtherAccount::class.java) { open(sazumi_bytes, "kucing-manis", sazumi_friend) }
    }

    @Test
    fun sealedFileOpensOnlyWhenUnchanged() {
        val (sazumi_info, sazumi_sealed) = SealedFile.lock(sazumi_photo, "$sazumi_me/chat/$sazumi_file")
        assertArrayEquals(sazumi_photo, SealedFile.unlock(sazumi_info, sazumi_sealed))
        assertTrue(SealedFile.matches(sazumi_info, sazumi_sealed))
        val sazumi_changed = sazumi_sealed.copyOf()
        sazumi_changed[100] = (sazumi_changed[100].toInt() xor 1).toByte()
        assertFalse(SealedFile.matches(sazumi_info, sazumi_changed))
        assertThrows(IOException::class.java) { SealedFile.unlock(sazumi_info, sazumi_changed) }
        assertThrows(IOException::class.java) { SealedFile.unlock(sazumi_info, sazumi_sealed.copyOf(sazumi_sealed.size - 1)) }
    }

    @Test
    fun filePathMustBelongToTheSender() {
        val (sazumi_info, _) = SealedFile.lock(ByteArray(10), "$sazumi_me/chat/$sazumi_file")
        assertTrue(sazumi_info.belongsTo(sazumi_me))
        assertFalse(sazumi_info.belongsTo(sazumi_friend))
        assertFalse(sazumi_info.copy(sazumi_path = "$sazumi_me/chat/../$sazumi_file").belongsTo(sazumi_me))
    }

    @Test
    fun mediaTypesAreToldApart() {
        fun of(sazumi_type: String) = Message(sazumi_file, sazumi_friend, sazumi_me, sazumi_type, sazumi_at = 1)
        assertEquals(listOf(false, false, true, true), listOf("photo", "video", "once_photo", "once_video").map { of(it).sazumi_once })
        assertEquals(listOf(false, true, false, true), listOf("photo", "video", "once_photo", "once_video").map { of(it).sazumi_video })
    }

    @Test
    fun statusOnlyMovesForward() {
        assertEquals(Status.sazumi_waiting, Status.raise(Status.sazumi_waiting, listOf(1, 0)))
        assertEquals(Status.sazumi_sent, Status.raise(Status.sazumi_waiting, listOf(1, 1)))
        assertEquals(Status.sazumi_sent, Status.raise(Status.sazumi_sent, listOf(3, 1)))
        assertEquals(Status.sazumi_delivered, Status.raise(Status.sazumi_sent, listOf(3, 2)))
        assertEquals(Status.sazumi_seen, Status.raise(Status.sazumi_delivered, listOf(3, 3)))
        assertEquals(Status.sazumi_seen, Status.raise(Status.sazumi_seen, listOf(1, 2)))
        assertEquals(Status.sazumi_sent, Status.raise(Status.sazumi_sent, emptyList()))
    }
}
