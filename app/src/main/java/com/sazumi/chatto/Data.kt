package com.sazumi.chatto

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable

@Entity
data class Setting(@PrimaryKey val sazumi_key: String, val sazumi_value: String)

@Serializable
@Entity
data class Person(
    @PrimaryKey val sazumi_id: String,
    val sazumi_username: String = "",
    val sazumi_name: String = "",
    val sazumi_about: String = "",
    val sazumi_photo: String = "",
    val sazumi_state: Int = 0,
    val sazumi_close: Boolean = false,
    val sazumi_blocked: Boolean = false,
    val sazumi_verified: Boolean = false,
    val sazumi_official: Boolean = false,
) {
    val sazumi_title get() = sazumi_name.ifEmpty { "New person" }

    fun canInvite() = sazumi_state == sazumi_friend && !sazumi_blocked

    fun requestResult(sazumi_kind: String, sazumi_target: String, sazumi_token: String?): Int {
        if (sazumi_target.isEmpty() || sazumi_target != sazumi_token || sazumi_blocked) return sazumi_state
        return when {
            sazumi_kind == "accept" && sazumi_state == sazumi_sent -> sazumi_friend
            sazumi_kind == "decline" && sazumi_state == sazumi_sent -> sazumi_known
            sazumi_kind == "cancel" && sazumi_state == sazumi_asking -> sazumi_known
            else -> sazumi_state
        }
    }

    companion object {
        const val sazumi_known = 0
        const val sazumi_asking = 1
        const val sazumi_friend = 2
        const val sazumi_sent = 3
    }
}

@Serializable
@Entity
data class Chat(
    @PrimaryKey val sazumi_id: String,
    val sazumi_group: Boolean = false,
    val sazumi_name: String = "",
    val sazumi_photo: String = "",
    val sazumi_photo_local: Int = 0,
    val sazumi_owner: String = "",
    val sazumi_members: String = "",
    val sazumi_state: Int = 2,
    val sazumi_muted: Boolean = false,
    val sazumi_at: Long = 0,
    val sazumi_pinned: Boolean = false,
) {
    val sazumi_people get() = sazumi_members.split(',').filter { it.isNotEmpty() }

    companion object {
        const val sazumi_request = 1
        const val sazumi_active = 2
        const val sazumi_left = 3
    }
}

@Serializable
@Entity(indices = [Index("sazumi_chat", "sazumi_at")])
data class Message(
    @PrimaryKey val sazumi_id: String,
    val sazumi_chat: String,
    val sazumi_sender: String,
    val sazumi_type: String,
    val sazumi_text: String = "",
    val sazumi_file: String = "",
    val sazumi_local: Int = 0,
    val sazumi_reply: String = "",
    val sazumi_seconds: Int = 0,
    val sazumi_wave: String = "",
    val sazumi_width: Int = 0,
    val sazumi_height: Int = 0,
    val sazumi_at: Long,
    val sazumi_status: Int = 0,
    val sazumi_link: String = "",
) {
    val sazumi_once get() = sazumi_type.startsWith("once_")
    val sazumi_video get() = sazumi_type.endsWith("video")

    companion object {
        const val sazumi_opened = 3
    }
}

@Serializable
@Entity(primaryKeys = ["sazumi_message", "sazumi_person"])
data class Love(val sazumi_message: String, val sazumi_person: String, val sazumi_emoji: String = "")

@Serializable
@Entity(primaryKeys = ["sazumi_message", "sazumi_person"])
data class Tick(val sazumi_message: String, val sazumi_person: String, val sazumi_status: Int)

@Entity(indices = [Index("sazumi_state"), Index("sazumi_envelope")])
data class Outbox(
    @PrimaryKey(autoGenerate = true) val sazumi_id: Long = 0,
    val sazumi_envelope: String,
    val sazumi_recipient: String,
    val sazumi_body: String,
    val sazumi_quiet: Boolean,
    val sazumi_message: String = "",
    val sazumi_file: String = "",
    val sazumi_kind: Int = 0,
    val sazumi_locked: String = "",
    val sazumi_state: Int = 0,
    val sazumi_again: Boolean = false,
    val sazumi_at: Long,
)

@Entity
data class Upload(@PrimaryKey val sazumi_path: String)

@Entity
data class Trash(@PrimaryKey val sazumi_path: String)

data class StorySummary(
    @androidx.room.Embedded val sazumi_story: Story,
    val sazumi_views: Int,
    val sazumi_reactions: Int,
    val sazumi_recipients: Int,
    val sazumi_audience: String?,
)

@Entity
data class Story(
    @PrimaryKey val sazumi_id: String,
    val sazumi_owner: String,
    val sazumi_kind: String,
    val sazumi_text: String,
    val sazumi_color: Int,
    val sazumi_file: String,
    val sazumi_local: Int,
    val sazumi_at: Long,
    val sazumi_seen: Boolean = false,
    val sazumi_loved: Boolean = false,
)

@Entity(primaryKeys = ["sazumi_story", "sazumi_person"])
data class StoryTarget(val sazumi_story: String, val sazumi_person: String)

@Entity(primaryKeys = ["sazumi_story", "sazumi_person"])
data class StoryView(
    val sazumi_story: String,
    val sazumi_person: String,
    val sazumi_at: Long,
    val sazumi_loved: Boolean = false,
)

@Entity
class SignalSession(@PrimaryKey val sazumi_name: String, val sazumi_record: ByteArray)

@Entity
class SignalIdentity(@PrimaryKey val sazumi_name: String, val sazumi_key: ByteArray)

@Entity(primaryKeys = ["sazumi_kind", "sazumi_id"])
class SignalKey(val sazumi_kind: String, val sazumi_id: Int, val sazumi_record: ByteArray, val sazumi_at: Long)

@Entity
data class SignalBase(@PrimaryKey val sazumi_id: String, val sazumi_at: Long)

data class ChatRow(
    @Embedded val sazumi_chat: Chat,
    val sazumi_person_name: String?,
    val sazumi_person_photo: String?,
    val sazumi_person_official: Boolean?,
    val sazumi_last_text: String?,
    val sazumi_last_type: String?,
    val sazumi_last_sender: String?,
    val sazumi_last_status: Int?,
    val sazumi_last_at: Long?,
    val sazumi_last_seconds: Int?,
    val sazumi_last_name: String?,
    val sazumi_unread: Int,
) {
    val sazumi_title
        get() = if (sazumi_chat.sazumi_group) sazumi_chat.sazumi_name else sazumi_person_name.orEmpty().ifEmpty { "New person" }
}

data class Viewer(
    val sazumi_person: String,
    val sazumi_name: String?,
    val sazumi_photo: String?,
    val sazumi_at: Long,
    val sazumi_loved: Boolean,
)

@Dao
interface ChattoDao {
    @Query("SELECT sazumi_value FROM Setting WHERE sazumi_key=:sazumi_key")
    fun setting(sazumi_key: String): String?

    @Query("SELECT sazumi_value FROM Setting WHERE sazumi_key=:sazumi_key")
    fun watchSetting(sazumi_key: String): Flow<String?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun putSetting(sazumi_setting: Setting)

    @Query("DELETE FROM Setting WHERE sazumi_key=:sazumi_key")
    fun dropSetting(sazumi_key: String)

    @Query("SELECT * FROM Person WHERE sazumi_id=:sazumi_id")
    fun person(sazumi_id: String): Person?

    @Query("SELECT * FROM Person ORDER BY sazumi_name COLLATE NOCASE")
    fun people(): List<Person>

    @Query("SELECT * FROM Person ORDER BY sazumi_name COLLATE NOCASE")
    fun watchPeople(): Flow<List<Person>>

    @Query("SELECT EXISTS(SELECT 1 FROM Message WHERE sazumi_chat=:sazumi_id AND sazumi_sender=:sazumi_id AND sazumi_type NOT IN ('notice','call'))")
    fun receivedFrom(sazumi_id: String): Boolean

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    fun addPerson(sazumi_person: Person): Long

    @Update
    fun updatePerson(sazumi_person: Person)

    @Query("SELECT * FROM Chat WHERE sazumi_id=:sazumi_id")
    fun chat(sazumi_id: String): Chat?

    @Query("SELECT * FROM Chat WHERE sazumi_id=:sazumi_id")
    fun watchChat(sazumi_id: String): Flow<Chat?>

    @Query("SELECT * FROM Chat")
    fun chats(): List<Chat>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    fun addChat(sazumi_chat: Chat): Long

    @Update
    fun updateChat(sazumi_chat: Chat)

    @Query("DELETE FROM Chat WHERE sazumi_id=:sazumi_id")
    fun dropChat(sazumi_id: String)

    @Query(
        """
        SELECT c.*, p.sazumi_name AS sazumi_person_name, p.sazumi_photo AS sazumi_person_photo,
            p.sazumi_official AS sazumi_person_official,
            m.sazumi_text AS sazumi_last_text, m.sazumi_type AS sazumi_last_type, m.sazumi_sender AS sazumi_last_sender,
            m.sazumi_status AS sazumi_last_status, m.sazumi_at AS sazumi_last_at, m.sazumi_seconds AS sazumi_last_seconds,
            s.sazumi_name AS sazumi_last_name,
            (SELECT COUNT(*) FROM Message u WHERE u.sazumi_chat=c.sazumi_id AND u.sazumi_sender!=:sazumi_me
                AND u.sazumi_status<3 AND u.sazumi_type!='notice') AS sazumi_unread
        FROM Chat c
        LEFT JOIN Person p ON p.sazumi_id=c.sazumi_id
        LEFT JOIN Message m ON m.rowid=(SELECT x.rowid FROM Message x WHERE x.sazumi_chat=c.sazumi_id
            ORDER BY x.sazumi_at DESC, x.rowid DESC LIMIT 1)
        LEFT JOIN Person s ON s.sazumi_id=m.sazumi_sender
        ORDER BY c.sazumi_pinned DESC, MAX(c.sazumi_at, COALESCE(m.sazumi_at, 0)) DESC
        """
    )
    fun watchChats(sazumi_me: String): Flow<List<ChatRow>>

    @Query("SELECT DISTINCT sazumi_chat FROM Message WHERE sazumi_type!='notice' AND instr(lower(sazumi_text), lower(:sazumi_text))>0")
    fun searchChats(sazumi_text: String): Flow<List<String>>

    @Query("SELECT * FROM Message WHERE sazumi_id=:sazumi_id")
    fun message(sazumi_id: String): Message?

    @Query("SELECT * FROM Message WHERE sazumi_chat=:sazumi_chat ORDER BY sazumi_at DESC, rowid DESC LIMIT :sazumi_limit")
    fun watchRoom(sazumi_chat: String, sazumi_limit: Int): Flow<List<Message>>

    @Query("SELECT * FROM Message WHERE sazumi_type='call' ORDER BY sazumi_at DESC LIMIT 200")
    fun watchCalls(): Flow<List<Message>>

    @Query("SELECT * FROM Message WHERE sazumi_type='call'")
    fun calls(): List<Message>

    @Query("SELECT * FROM Message WHERE sazumi_chat=:sazumi_chat")
    fun messagesOf(sazumi_chat: String): List<Message>

    @Query("SELECT * FROM Message ORDER BY sazumi_at, rowid LIMIT :sazumi_limit OFFSET :sazumi_skip")
    fun messagePage(sazumi_limit: Int, sazumi_skip: Int): List<Message>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    fun addMessage(sazumi_message: Message): Long

    @Query("UPDATE Message SET sazumi_status=:sazumi_status WHERE sazumi_id=:sazumi_id AND sazumi_status<:sazumi_status")
    fun raiseMessage(sazumi_id: String, sazumi_status: Int)

    @Query("UPDATE Message SET sazumi_local=:sazumi_local WHERE sazumi_id=:sazumi_id")
    fun localMessage(sazumi_id: String, sazumi_local: Int)

    @Query("UPDATE Message SET sazumi_local=3, sazumi_file='' WHERE sazumi_id=:sazumi_id")
    fun finishOnce(sazumi_id: String)

    @Query(
        """
        UPDATE Message SET sazumi_type='gone', sazumi_text='', sazumi_file='', sazumi_local=0, sazumi_reply='',
            sazumi_seconds=0, sazumi_wave='', sazumi_width=0, sazumi_height=0, sazumi_link='' WHERE sazumi_id=:sazumi_id
        """
    )
    fun eraseMessage(sazumi_id: String)

    @Query("DELETE FROM Message WHERE sazumi_id=:sazumi_id")
    fun dropMessage(sazumi_id: String)

    @Query("DELETE FROM Love WHERE sazumi_message=:sazumi_id")
    fun dropLoves(sazumi_id: String)

    @Query("DELETE FROM Tick WHERE sazumi_message=:sazumi_id")
    fun dropTicks(sazumi_id: String)

    @Query("DELETE FROM Outbox WHERE sazumi_message=:sazumi_id")
    fun dropOutboxOf(sazumi_id: String)

    @Query(
        """
        SELECT m.* FROM Message m JOIN Chat c ON c.sazumi_id=m.sazumi_chat
        WHERE m.sazumi_sender!=:sazumi_me AND m.sazumi_type!='notice' AND m.sazumi_status=1 ORDER BY m.sazumi_at
        """
    )
    fun unreceipted(sazumi_me: String): List<Message>

    @Query("SELECT * FROM Message WHERE sazumi_chat=:sazumi_chat AND sazumi_sender!=:sazumi_me AND sazumi_status<3 AND sazumi_type!='notice'")
    fun unseen(sazumi_chat: String, sazumi_me: String): List<Message>

    @Query(
        """
        SELECT m.* FROM Message m JOIN Chat c ON c.sazumi_id=m.sazumi_chat
        WHERE m.sazumi_local=0 AND m.sazumi_file!='' AND c.sazumi_state!=1 ORDER BY m.sazumi_at DESC
        """
    )
    fun missingFiles(): List<Message>

    @Query("DELETE FROM Message WHERE sazumi_chat NOT IN (SELECT sazumi_id FROM Chat) AND sazumi_at<:sazumi_before")
    fun dropLost(sazumi_before: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    fun addLove(sazumi_love: Love): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun putLove(sazumi_love: Love)

    @Query("DELETE FROM Love WHERE sazumi_message=:sazumi_message AND sazumi_person=:sazumi_person")
    fun dropLove(sazumi_message: String, sazumi_person: String)

    @Query("SELECT l.* FROM Love l JOIN Message m ON m.sazumi_id=l.sazumi_message WHERE m.sazumi_chat=:sazumi_chat")
    fun watchLoves(sazumi_chat: String): Flow<List<Love>>

    @Query("SELECT * FROM Love")
    fun loves(): List<Love>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    fun addTick(sazumi_tick: Tick): Long

    @Query("SELECT * FROM Tick WHERE sazumi_message=:sazumi_message")
    fun ticks(sazumi_message: String): List<Tick>

    @Query("SELECT * FROM Tick")
    fun allTicks(): List<Tick>

    @Query("UPDATE Tick SET sazumi_status=:sazumi_status WHERE sazumi_message=:sazumi_message AND sazumi_person=:sazumi_person AND sazumi_status<:sazumi_status")
    fun raiseTick(sazumi_message: String, sazumi_person: String, sazumi_status: Int): Int

    @Query("SELECT t.* FROM Tick t JOIN Message m ON m.sazumi_id=t.sazumi_message WHERE m.sazumi_chat=:sazumi_chat AND t.sazumi_person=:sazumi_person")
    fun ticksIn(sazumi_chat: String, sazumi_person: String): List<Tick>

    @Query("DELETE FROM Tick WHERE sazumi_message=:sazumi_message AND sazumi_person=:sazumi_person")
    fun dropTick(sazumi_message: String, sazumi_person: String)

    @Insert
    fun addOutbox(sazumi_outbox: Outbox): Long

    @Update
    fun updateOutbox(sazumi_outbox: Outbox)

    @Query("SELECT * FROM Outbox WHERE sazumi_state=0 ORDER BY sazumi_id")
    fun waiting(): List<Outbox>

    @Query("SELECT * FROM Outbox WHERE sazumi_id=:sazumi_id AND sazumi_state=0")
    fun stillWaiting(sazumi_id: Long): Outbox?

    @Query("SELECT * FROM Outbox WHERE sazumi_envelope=:sazumi_envelope")
    fun outboxOf(sazumi_envelope: String): Outbox?

    @Query(
        """
        SELECT o.* FROM Outbox o JOIN Tick t ON t.sazumi_message=o.sazumi_message AND t.sazumi_person=o.sazumi_recipient
        WHERE o.sazumi_recipient=:sazumi_person AND o.sazumi_state=1 AND o.sazumi_again=0 AND t.sazumi_status=1 ORDER BY o.sazumi_id
        """
    )
    fun undelivered(sazumi_person: String): List<Outbox>

    @Query("DELETE FROM Outbox WHERE sazumi_state=1 AND sazumi_at<:sazumi_before")
    fun dropOldOutbox(sazumi_before: Long)

    @Query("DELETE FROM Outbox WHERE sazumi_recipient=:sazumi_person AND sazumi_state=0")
    fun dropWaitingFor(sazumi_person: String)

    @Query("SELECT COUNT(*) FROM Outbox WHERE sazumi_file=:sazumi_path AND sazumi_state=0")
    fun waitingFile(sazumi_path: String): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    fun addUpload(sazumi_upload: Upload)

    @Query("SELECT COUNT(*) FROM Upload WHERE sazumi_path=:sazumi_path")
    fun needsUpload(sazumi_path: String): Int

    @Query("DELETE FROM Upload WHERE sazumi_path=:sazumi_path")
    fun dropUpload(sazumi_path: String)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    fun addTrash(sazumi_trash: Trash)

    @Query("SELECT sazumi_path FROM Trash LIMIT 100")
    fun trash(): List<String>

    @Query("DELETE FROM Trash WHERE sazumi_path IN (:sazumi_paths)")
    fun dropTrash(sazumi_paths: List<String>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    fun addStory(sazumi_story: Story): Long

    @Query("SELECT * FROM Story WHERE sazumi_id=:sazumi_id")
    fun story(sazumi_id: String): Story?

    @Query("SELECT * FROM Story WHERE sazumi_at>:sazumi_after ORDER BY sazumi_at")
    fun watchStories(sazumi_after: Long): Flow<List<Story>>

    @Query(
        """
        SELECT s.*,
            (SELECT COUNT(*) FROM StoryView WHERE sazumi_story=s.sazumi_id) AS sazumi_views,
            (SELECT COUNT(*) FROM StoryView WHERE sazumi_story=s.sazumi_id AND sazumi_loved=1) AS sazumi_reactions,
            (SELECT COUNT(*) FROM StoryTarget WHERE sazumi_story=s.sazumi_id) AS sazumi_recipients,
            (SELECT sazumi_value FROM Setting WHERE sazumi_key='audience:' || s.sazumi_id) AS sazumi_audience
        FROM Story s WHERE s.sazumi_owner=:sazumi_me AND s.sazumi_at>:sazumi_after
        ORDER BY s.sazumi_at, s.sazumi_id
        """
    )
    fun watchMyStories(sazumi_me: String, sazumi_after: Long): Flow<List<StorySummary>>

    @Query(
        """
        SELECT p.* FROM StoryTarget t JOIN Person p ON p.sazumi_id=t.sazumi_person
        WHERE t.sazumi_story=:sazumi_id ORDER BY p.sazumi_name COLLATE NOCASE
        """
    )
    fun watchStoryRecipients(sazumi_id: String): Flow<List<Person>>

    @Query("SELECT * FROM Story WHERE sazumi_at<=:sazumi_before")
    fun oldStories(sazumi_before: Long): List<Story>

    @Query("SELECT * FROM Story WHERE sazumi_owner=:sazumi_owner")
    fun storiesOf(sazumi_owner: String): List<Story>

    @Query("SELECT * FROM Story WHERE sazumi_local=0")
    fun missingStories(): List<Story>

    @Update
    fun updateStory(sazumi_story: Story)

    @Query("DELETE FROM Story WHERE sazumi_id=:sazumi_id")
    fun dropStory(sazumi_id: String)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    fun addTarget(sazumi_target: StoryTarget)

    @Query("SELECT * FROM StoryTarget WHERE sazumi_story=:sazumi_story")
    fun targets(sazumi_story: String): List<StoryTarget>

    @Query("SELECT COUNT(*) FROM StoryTarget WHERE sazumi_story=:sazumi_story AND sazumi_person=:sazumi_person")
    fun isTarget(sazumi_story: String, sazumi_person: String): Int

    @Query("DELETE FROM StoryTarget WHERE sazumi_story=:sazumi_story")
    fun dropTargets(sazumi_story: String)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    fun addView(sazumi_view: StoryView): Long

    @Query("UPDATE StoryView SET sazumi_loved=:sazumi_loved WHERE sazumi_story=:sazumi_story AND sazumi_person=:sazumi_person")
    fun loveView(sazumi_story: String, sazumi_person: String, sazumi_loved: Boolean)

    @Query("DELETE FROM StoryView WHERE sazumi_story=:sazumi_story")
    fun dropViews(sazumi_story: String)

    @Query(
        """
        SELECT v.sazumi_person, p.sazumi_name, p.sazumi_photo, v.sazumi_at, v.sazumi_loved
        FROM StoryView v LEFT JOIN Person p ON p.sazumi_id=v.sazumi_person
        WHERE v.sazumi_story=:sazumi_story ORDER BY v.sazumi_at DESC
        """
    )
    fun watchViewers(sazumi_story: String): Flow<List<Viewer>>

    @Query("SELECT COUNT(DISTINCT v.sazumi_person) FROM StoryView v JOIN Story s ON s.sazumi_id=v.sazumi_story WHERE s.sazumi_at>:sazumi_after")
    fun watchViewTotal(sazumi_after: Long): Flow<Int>

    @Query("SELECT * FROM SignalSession WHERE sazumi_name=:sazumi_name")
    fun session(sazumi_name: String): SignalSession?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun putSession(sazumi_session: SignalSession)

    @Query("DELETE FROM SignalSession WHERE sazumi_name=:sazumi_name")
    fun dropSession(sazumi_name: String)

    @Query("SELECT * FROM SignalIdentity WHERE sazumi_name=:sazumi_name")
    fun identity(sazumi_name: String): SignalIdentity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun putIdentity(sazumi_identity: SignalIdentity)

    @Query("SELECT * FROM SignalKey WHERE sazumi_kind=:sazumi_kind AND sazumi_id=:sazumi_id")
    fun key(sazumi_kind: String, sazumi_id: Int): SignalKey?

    @Query("SELECT * FROM SignalKey WHERE sazumi_kind=:sazumi_kind ORDER BY sazumi_id")
    fun keys(sazumi_kind: String): List<SignalKey>

    @Query("SELECT COALESCE(MAX(sazumi_id), 0) FROM SignalKey WHERE sazumi_kind=:sazumi_kind")
    fun lastKey(sazumi_kind: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun putKey(sazumi_key: SignalKey)

    @Query("DELETE FROM SignalKey WHERE sazumi_kind=:sazumi_kind AND sazumi_id=:sazumi_id")
    fun dropKey(sazumi_kind: String, sazumi_id: Int)

    @Query("DELETE FROM SignalKey WHERE sazumi_kind!='once' AND sazumi_at<:sazumi_before")
    fun dropOldKeys(sazumi_before: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    fun addBase(sazumi_base: SignalBase): Long

    @Query("DELETE FROM SignalBase WHERE sazumi_at<:sazumi_before")
    fun dropOldBases(sazumi_before: Long)
}

@Database(
    entities = [
        Setting::class, Person::class, Chat::class, Message::class, Love::class, Tick::class, Outbox::class,
        Upload::class, Trash::class, Story::class, StoryTarget::class, StoryView::class,
        SignalSession::class, SignalIdentity::class, SignalKey::class, SignalBase::class,
    ],
    version = 5,
    exportSchema = false,
)
abstract class ChattoDb : RoomDatabase() {
    abstract fun dao(): ChattoDao
}
