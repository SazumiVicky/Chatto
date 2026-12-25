package com.sazumi.chatto

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FriendTest {
    private val sazumi_pending = Person("peer", sazumi_state = Person.sazumi_sent)

    @Test
    fun onlyAcceptedUnblockedFriendsCanJoin() {
        assertFalse(sazumi_pending.canInvite())
        assertFalse(sazumi_pending.copy(sazumi_state = Person.sazumi_asking).canInvite())
        assertFalse(Person("peer").canInvite())
        val sazumi_accepted = sazumi_pending.copy(sazumi_state = sazumi_pending.requestResult("accept", "current", "current"))
        assertTrue(sazumi_accepted.canInvite())
        assertFalse(sazumi_accepted.copy(sazumi_blocked = true).canInvite())
    }

    @Test
    fun lateRepliesCannotAcceptAnotherRequest() {
        assertEquals(Person.sazumi_sent, sazumi_pending.requestResult("accept", "old", "current"))
        assertEquals(Person.sazumi_known, Person("peer").requestResult("accept", "old", null))
        assertEquals(Person.sazumi_sent, sazumi_pending.requestResult("decline", "old", "current"))
    }

    @Test
    fun declineAndCancelMatchTheirDirection() {
        val sazumi_incoming = sazumi_pending.copy(sazumi_state = Person.sazumi_asking)
        assertEquals(Person.sazumi_known, sazumi_pending.requestResult("decline", "id", "id"))
        assertEquals(Person.sazumi_known, sazumi_incoming.requestResult("cancel", "id", "id"))
        assertEquals(Person.sazumi_asking, sazumi_incoming.requestResult("accept", "id", "id"))
        assertEquals(Person.sazumi_sent, sazumi_pending.requestResult("cancel", "id", "id"))
    }
}
