package com.bangiapps.aicleaner.shield

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentRulesTest {
    private fun kind(text: String) = DocumentRules.classify(text)

    @Test
    fun `receipts in the app's Latin languages are protected`() {
        listOf(
            "MİGROS TİCARET A.Ş.\nFİŞ NO: 0042\nTOPKDV *12,40\nTOPLAM *248,90",
            "e-Arşiv Fatura\nÖdenecek Tutar 1.299,00 TL",
            "Tax Invoice\nTotal $ 42.10",
            "REWE\nSumme EUR 23,90\nMwSt 7%",
            "Factura simplificada\nTotal 18,50 €",
            "Ticket de caisse\nTotal 7,20 €",
            "Scontrino\nTotale 12,00",
            "CUPOM FISCAL\nValor total R$ 55,30",
            "Struk belanja\nTotal Rp 45.000",
        ).forEach { assertEquals(it, DocumentKind.RECEIPT, kind(it)) }
    }

    @Test
    fun `bank papers are protected by their words or a valid iban`() {
        assertEquals(DocumentKind.BANK, kind("Havale Dekontu\nAlıcı: A. Yılmaz"))
        assertEquals(DocumentKind.BANK, kind("Kontoauszug Nr. 4"))
        assertEquals(DocumentKind.BANK, kind("bana at: TR33 0006 1005 1978 6457 8413 26"))
        assertEquals(DocumentKind.BANK, kind("DE89370400440532013000"))
    }

    @Test
    fun `a wrong iban check number is not a bank paper`() {
        assertFalse(DocumentRules.hasValidIban("TR34 0006 1005 1978 6457 8413 26"))
    }

    @Test
    fun `identity papers are protected`() {
        assertEquals(DocumentKind.ID, kind("TÜRKİYE CUMHURİYETİ KİMLİK KARTI"))
        assertEquals(DocumentKind.ID, kind("P<UTOERIKSSON<<ANNA<MARIA<<<<<<<<<<<<<<<<<<<"))
        assertEquals(DocumentKind.ID, kind("PASSPORT\nSurname DOE\nNationality UTOPIAN"))
        assertEquals(DocumentKind.ID, kind("Führerschein"))
    }

    @Test
    fun `tickets, recovery codes and signed papers are protected`() {
        assertEquals(DocumentKind.TRAVEL, kind("BOARDING PASS\nGate B12"))
        assertEquals(DocumentKind.TRAVEL, kind("Uçuş TK1951 Koltuk 14A Kalkış 09:40"))
        assertEquals(DocumentKind.CODES, kind("Save your backup codes\n1234 5678\n8765 4321"))
        assertEquals(DocumentKind.CODES, kind("Kurtarma kodların"))
        assertEquals(DocumentKind.OFFICIAL, kind("Kira Sözleşmesi"))
        assertEquals(DocumentKind.OFFICIAL, kind("Service agreement ... Signature"))
    }

    @Test
    fun `ordinary screenshots are not documents`() {
        listOf(
            "",
            "iyi geceler canım yarın görüşürüz",
            "Level 42 Score 12500 Tap to continue",
            "The fisherman said that total silence helps",
            "Trending now: 10 recipes for dinner",
            "%50 indirim! 199,90 TL Sepete ekle",
            "I signed up for a new gym",
        ).forEach { assertNull(it, kind(it)) }
    }

    @Test
    fun `a file name alone can protect a file in any alphabet`() {
        assertEquals(DocumentKind.CODES, DocumentRules.fromName("github-recovery-codes.txt"))
        assertEquals(DocumentKind.RECEIPT, DocumentRules.fromName("Fatura_2026_11.pdf"))
        assertEquals(DocumentKind.ID, DocumentRules.fromName("паспорт скан.jpg"))
        assertEquals(DocumentKind.RECEIPT, DocumentRules.fromName("فاتورة.pdf"))
        assertNull(DocumentRules.fromName("Screenshot_20261102-101500.png"))
        assertNull(DocumentRules.fromName("IMG-20261102-WA0007.jpg"))
    }

    @Test
    fun `nothing found proves nothing on a phone with another alphabet`() {
        assertTrue(DocumentRules.trustsNothingFound(listOf("tr")))
        assertFalse(DocumentRules.trustsNothingFound(listOf("ru")))
        assertFalse(DocumentRules.trustsNothingFound(listOf("en", "ar")))
        assertFalse(DocumentRules.trustsNothingFound(emptyList()))
    }
}
