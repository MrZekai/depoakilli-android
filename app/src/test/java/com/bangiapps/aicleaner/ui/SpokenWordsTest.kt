package com.bangiapps.aicleaner.ui

import com.bangiapps.aicleaner.guide.FileAdvice
import com.bangiapps.aicleaner.ui.motion.spokenWords
import org.junit.Assert.assertEquals
import org.junit.Test

class SpokenWordsTest {
    @Test
    fun aShortLastWordStaysWithTheOneBeforeIt() {
        assertEquals(listOf("275", "dosya", "seçtim.", "Bakalım\u00A0mı?"), spokenWords("275 dosya seçtim. Bakalım mı?"))
    }

    @Test
    fun longLastWordsAndShortSentencesStayAsTheyAre() {
        assertEquals(listOf("In", "den", "Papierkorb?"), spokenWords("In den Papierkorb?"))
        assertEquals(listOf("All", "done."), spokenWords("All done."))
    }

    @Test
    fun aFileTheScanSaidNothingAboutIsNeverAdvisedAway() {
        assertEquals(FileAdvice.UNSURE, FileAdvice.ofPath("Download/"))
        assertEquals(FileAdvice.YOUR_SHOT, FileAdvice.ofPath("DCIM/Camera/"))
    }
}
