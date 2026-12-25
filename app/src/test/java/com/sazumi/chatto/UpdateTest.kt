package com.sazumi.chatto

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UpdateTest {
    @Test
    fun readsTheBuildNumberFromTheReleaseLink() {
        val sazumi_link = "https://github.com/SazumiVicky/Chatto/releases/tag/v1.1.0-build.12.1"
        assertEquals("v1.1.0-build.12.1" to 12, releaseOf(sazumi_link))
    }

    @Test
    fun ignoresLinksWithoutARelease() {
        assertNull(releaseOf("https://github.com/SazumiVicky/Chatto/releases"))
        assertNull(releaseOf("https://github.com/SazumiVicky/Chatto/releases/tag/v1.1.0-build.12.1/../other"))
        assertNull(releaseOf(""))
    }

    @Test
    fun readsRelaysWithAndWithoutPassword() {
        val sazumi_text = """{"iceServers":[{"urls":["stun:a:1"]},{"urls":["turn:b:2","turns:b:3"],"username":"u","credential":"c"}]}"""
        val sazumi_servers = sazumi_json.decodeFromString(RelayReply.serializer(), sazumi_text).sazumi_servers
        assertEquals(RelayRow(listOf("stun:a:1")), sazumi_servers[0])
        assertEquals(RelayRow(listOf("turn:b:2", "turns:b:3"), "u", "c"), sazumi_servers[1])
    }
}
