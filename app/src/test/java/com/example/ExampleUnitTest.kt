package com.example

import com.example.noir.core.ai.NoirAiRepository
import com.example.noir.core.model.noirStringsFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun `offline natural language query parser handles English and Bangla`() {
        val repo = NoirAiRepository()

        val enMusic = repo.parseNaturalLanguageQueryOffline("play my most played rock songs today")
        assertEquals("MUSIC", enMusic.mediaTypeFilter)
        assertEquals("MOST_PLAYED", enMusic.sortPreference)
        assertEquals("TODAY", enMusic.timeHint)
        assertTrue(enMusic.keywords.contains("rock"))

        val bnPhoto = repo.parseNaturalLanguageQueryOffline("গত সপ্তাহের আমার সেরা ছবি দেখাও")
        assertEquals("PHOTO", bnPhoto.mediaTypeFilter)
        assertEquals("LAST_WEEK", bnPhoto.timeHint)
    }

    @Test
    fun `localization preserves exact NOIR brand name across English and Bangla`() {
        assertEquals("𝗡Ø𝗜𝗥 🏴", noirStringsFor("en").appName)
        assertEquals("𝗡Ø𝗜𝗥 🏴", noirStringsFor("bn").appName)
        assertEquals("সংগীত", noirStringsFor("bn").tabMusic)
        assertEquals("Music", noirStringsFor("en").tabMusic)
    }
}
