package com.sazumi.chatto

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LinkTest {
    @Test
    fun readsTheTitleTextAndPicture() {
        val sazumi_facts = factsOf(
            """
            <head><title>Plain</title>
            <meta property="og:title" content="It's a > b"/>
            <META content='A "short" text' name='description'>
            <meta property=og:image content=https://example.com/a.jpg>
            <meta property="og:image" content="https://example.com/b.jpg"></head>
            """
        )
        assertEquals("It's a > b", sazumi_facts.sazumi_title)
        assertEquals("A \"short\" text", sazumi_facts.sazumi_text)
        assertEquals("https://example.com/a.jpg", sazumi_facts.sazumi_picture)
    }

    @Test
    fun fallsBackToThePageTitle() {
        val sazumi_facts = factsOf("<title>Only this</title><meta charset=\"utf-8\"><meta property=\"og:title\" content=\"\">")
        assertEquals("Only this", sazumi_facts.sazumi_title)
        assertEquals("", sazumi_facts.sazumi_picture)
    }

    @Test
    fun acceptsOnlyLinksThatAreInTheMessage() {
        val sazumi_link = Link("https://www.example.com/page", "Title")
        assertEquals(sazumi_link, Links.accept(sazumi_link, "see example.com/page"))
        assertNull(Links.accept(sazumi_link, "see example.org"))
        assertNull(Links.accept(Link("file://example.com/page", "Title"), "see example.com"))
        assertEquals(sazumi_link, decodeLink(encodeLink(sazumi_link)))
    }
}
