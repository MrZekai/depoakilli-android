package com.bangiapps.aicleaner.shield

import java.text.Normalizer
import java.util.Locale

/** What a protected file looks like. Only this word is ever kept, never the text. */
enum class DocumentKind { RECEIPT, BANK, ID, TRAVEL, CODES, OFFICIAL, LOCKED }

/**
 * Tells a document from an ordinary picture by the text read in it. Pure;
 * unit-tested. Cautious on purpose: a picture wrongly kept costs a little
 * space, a receipt wrongly suggested costs the receipt.
 */
object DocumentRules {
    /** Raised whenever a rule changes, so every file is read again. */
    const val VERSION = 1

    /** The kind of document this text belongs to, or null. */
    fun classify(text: String): DocumentKind? {
        if (MRZ.containsMatchIn(text.replace(" ", ""))) return DocumentKind.ID
        val t = normalize(text)
        if (t.isBlank()) return null
        if (hasAny(t, CODES)) return DocumentKind.CODES
        if (hasValidIban(text)) return DocumentKind.BANK
        if (hasAny(t, ID_STRONG) || count(t, ID_WEAK) >= 3) return DocumentKind.ID
        if (hasAny(t, BANK_STRONG) || count(t, BANK_WEAK) >= 3) return DocumentKind.BANK
        if (hasAny(t, TRAVEL_STRONG) || count(t, TRAVEL_WEAK) >= 3) return DocumentKind.TRAVEL
        val amount = AMOUNT.containsMatchIn(text)
        if (amount && hasAny(t, RECEIPT_WORDS)) return DocumentKind.RECEIPT
        if (amount && hasAny(t, TOTAL_WORDS) && hasAny(t, TAX_WORDS)) return DocumentKind.RECEIPT
        if (hasAny(t, OFFICIAL_STRONG)) return DocumentKind.OFFICIAL
        if (hasAny(t, OFFICIAL_WEAK) && hasAny(t, SIGNED_WORDS)) return DocumentKind.OFFICIAL
        return null
    }

    /** A file name can say it all, in any alphabet, without reading the file. */
    fun fromName(name: String): DocumentKind? {
        val lower = name.lowercase(Locale.ROOT)
        NAMES_ANY_ALPHABET.forEach { (kind, words) -> if (words.any(lower::contains)) return kind }
        val t = normalize(name.substringBeforeLast('.'))
        return when {
            hasAny(t, CODES) -> DocumentKind.CODES
            hasAny(t, ID_STRONG) || hasAny(t, ID_NAMES) -> DocumentKind.ID
            hasAny(t, BANK_STRONG) -> DocumentKind.BANK
            hasAny(t, TRAVEL_STRONG) -> DocumentKind.TRAVEL
            hasAny(t, RECEIPT_WORDS) -> DocumentKind.RECEIPT
            hasAny(t, OFFICIAL_STRONG) || hasAny(t, OFFICIAL_WEAK) -> DocumentKind.OFFICIAL
            else -> null
        }
    }

    /**
     * The reader knows Latin letters only. On a phone set to another alphabet
     * "no document text found" proves nothing, so it never opens the way to a
     * suggestion there.
     */
    fun trustsNothingFound(languages: List<String>): Boolean =
        languages.isNotEmpty() && languages.none { it.lowercase(Locale.ROOT) in OTHER_ALPHABETS }

    /** Lower case, no accents, single spaces, padded so a phrase can be matched as whole words. */
    internal fun normalize(text: String): String {
        val lower = text.lowercase(Locale.ROOT).replace("ı", "i").replace("ß", "ss").replace("i̇", "i")
        val plain = Normalizer.normalize(lower, Normalizer.Form.NFD).replace(MARKS, "")
        return " " + plain.replace(NOT_WORD, " ").trim() + " "
    }

    /** Whole word for short phrases; longer ones may carry an ending ("faturası", "invoices"). */
    private fun has(t: String, phrase: String): Boolean =
        if (phrase.length <= 4) t.contains(" $phrase ") else t.contains(" $phrase")

    private fun hasAny(t: String, phrases: Collection<String>) = phrases.any { has(t, it) }

    private fun count(t: String, phrases: Collection<String>) = phrases.count { has(t, it) }

    /** An IBAN with a correct check number, spaces allowed. */
    internal fun hasValidIban(text: String): Boolean = IBAN.findAll(text.uppercase(Locale.ROOT)).any { match ->
        val compact = match.value.filter(Char::isLetterOrDigit)
        // The pattern may run into the next word; each country has one length.
        val length = IBAN_LENGTHS[compact.take(2)]
        length != null && compact.length >= length && validIban(compact.take(length))
    }

    private fun validIban(iban: String): Boolean {
        val moved = iban.drop(4) + iban.take(4)
        var rest = 0
        for (c in moved) {
            val digits = if (c.isDigit()) c.toString() else (c - 'A' + 10).toString()
            for (d in digits) rest = (rest * 10 + (d - '0')) % 97
        }
        return rest == 1
    }

    private val MARKS = Regex("\\p{Mn}+")
    private val NOT_WORD = Regex("[^a-z0-9]+")
    private val IBAN = Regex("\\b[A-Z]{2}\\d{2}(?: ?[A-Z0-9]){11,30}")
    private val IBAN_LENGTHS: Map<String, Int> = (
        "TR26 DE22 ES24 FR27 IT27 PT25 NL18 GB22 BE16 AT20 CH21 PL28 SE24 DK18 NO15 FI18 IE22 LU20 GR27 RO24 BG22 CZ24 SK24 HU28 HR21 SI19 LT20 LV21 EE20 CY28 MT31 MC27 SM27 LI21 " +
            "SA24 AE23 QA29 KW30 BH22 JO30 LB28 TN24 UA29 GE22 AZ28 KZ20 IL23 BR29 RS22 BA20 MK19 AL28 MD24 EG29 PK24"
        ).split(' ').associate { it.take(2) to it.drop(2).toInt() }
    private val MRZ = Regex("(P[A-Z<][A-Z]{3}|I[A-Z<][A-Z]{3}|AC[A-Z]{3})[A-Z0-9<]{10,}<<")

    /** 12,50 · 1.299,00 · 1,299.00 with or without a currency; a bare whole number is not an amount. */
    private val AMOUNT = Regex("\\d{1,3}(?:[.,\\s]\\d{3})*[.,]\\d{2}(?!\\d)|(?:[₺$€£]|\\b(?:TL|TRY|USD|EUR|GBP|BRL|IDR|Rp))\\s?\\d|\\d\\s?(?:[₺$€£]|(?:TL|TRY|USD|EUR|GBP|BRL|IDR)\\b)")

    private val CODES = listOf(
        "recovery code", "backup code", "recovery phrase", "seed phrase", "secret phrase", "recovery key", "recovery kit", "emergency kit",
        "kurtarma kod", "yedek kod", "kurtarma anahtar", "gizli kelime", "wiederherstellungscode", "wiederherstellungsschlussel", "backupcode", "ersatzcode",
        "codigo de recuperacion", "codigos de recuperacion", "codigo de respaldo", "codigos de respaldo", "frase semilla", "clave de recuperacion",
        "code de recuperation", "codes de recuperation", "code de secours", "codes de secours", "phrase de recuperation", "cle de recuperation",
        "codice di recupero", "codici di recupero", "codici di backup", "frase di recupero", "chiave di recupero",
        "codigo de recuperacao", "codigos de recuperacao", "codigos de backup", "frase de recuperacao", "chave de recuperacao",
        "kode pemulihan", "kode cadangan", "frasa pemulihan", "kunci pemulihan",
    )
    private val ID_STRONG = listOf(
        "identity card", "identification card", "driving licence", "driving license", "driver license", "drivers license", "driver s license", "residence permit",
        "kimlik kart", "nufus cuzdan", "surucu belges", "oturma izni", "ikamet izni", "tc kimlik no", "t c kimlik no",
        "personalausweis", "reisepass", "fuhrerschein", "aufenthaltstitel", "documento nacional de identidad", "permiso de conducir", "licencia de conducir", "permiso de residencia",
        "carte nationale d identite", "carte d identite", "permis de conduire", "titre de sejour", "carta d identita", "patente di guida", "permesso di soggiorno",
        "carteira de identidade", "carteira nacional de habilitacao", "registro geral", "kartu tanda penduduk", "surat izin mengemudi", "kartu keluarga",
    )
    private val ID_WEAK = listOf(
        "passport", "pasaport", "passeport", "pasaporte", "passaporto", "passaporte", "paspor", "nationality", "uyrugu", "surname", "soyadi", "given names", "date of birth",
        "dogum tarihi", "date of expiry", "son gecerlilik", "geburtsdatum", "staatsangehorigkeit", "nacionalidad", "fecha de nacimiento", "nationalite", "date de naissance",
        "cittadinanza", "data di nascita", "nacionalidade", "data de nascimento", "kewarganegaraan", "tempat tgl lahir", "republic of", "turkiye cumhuriyeti", "document no", "belge no", "seri no",
    )
    private val ID_NAMES = listOf("passport", "pasaport", "passeport", "pasaporte", "passaporto", "passaporte", "paspor", "kimlik", "ehliyet", "ausweis", "visa", "vize", "ktp")
    private val BANK_STRONG = listOf(
        "account statement", "bank statement", "credit card statement", "statement of account", "payment confirmation", "transfer receipt", "proof of payment", "wire transfer",
        "dekont", "hesap ozeti", "hesap ekstresi", "kart ekstresi", "islem dekontu", "para transferi", "kontoauszug", "zahlungsbestatigung", "uberweisungsbeleg",
        "extracto bancario", "estado de cuenta", "comprobante de transferencia", "justificante de pago", "comprobante de pago", "releve de compte", "ordre de virement", "confirmation de virement",
        "estratto conto", "ricevuta di bonifico", "conferma di pagamento", "extrato bancario", "comprovante de transferencia", "comprovante de pagamento", "comprovante pix",
        "bukti transfer", "bukti pembayaran", "rekening koran", "mutasi rekening",
    )
    private val BANK_WEAK = listOf(
        "iban", "bic", "swift", "havale", "eft", "fast", "bank", "banka", "account no", "account number", "hesap no", "alici", "gonderen", "beneficiary", "sender", "reference no", "referans no",
        "islem no", "konto", "uberweisung", "empfanger", "transferencia", "beneficiario", "cuenta", "virement", "beneficiaire", "compte", "bonifico", "conto", "conta", "rekening", "penerima",
    )
    private val TRAVEL_STRONG = listOf(
        "boarding pass", "e ticket", "electronic ticket", "booking reference", "booking confirmation", "reservation number", "confirmation number", "binis kart", "e bilet", "rezervasyon no", "rezervasyon numara", "pnr",
        "bordkarte", "buchungsnummer", "buchungsbestatigung", "tarjeta de embarque", "localizador", "numero de reserva", "carte d embarquement", "numero de reservation", "reference de reservation",
        "carta d imbarco", "numero di prenotazione", "codice prenotazione", "cartao de embarque", "codigo da reserva", "kode booking", "kode pemesanan",
    )
    private val TRAVEL_WEAK = listOf("flight", "ucus", "gate", "kapi", "seat", "koltuk", "passenger", "yolcu", "departure", "kalkis", "arrival", "varis", "check in", "vuelo", "asiento", "vol", "siege", "volo", "posto", "voo", "assento", "flug", "sitz")
    private val RECEIPT_WORDS = listOf(
        "receipt", "invoice", "tax invoice", "order confirmation", "fatura", "fis no", "e arsiv", "makbuz", "satis fisi", "perakende satis", "rechnung", "quittung", "kassenbon", "kassenbeleg", "bestellbestatigung",
        "factura", "recibo", "ticket de compra", "facture", "recu", "ticket de caisse", "fattura", "ricevuta", "scontrino", "nota fiscal", "cupom fiscal", "danfe", "struk", "kwitansi", "faktur", "nota pembelian",
    )
    private val TOTAL_WORDS = listOf("total", "subtotal", "toplam", "genel toplam", "odenecek", "summe", "gesamt", "gesamtbetrag", "importe", "montant", "totale", "importo", "valor total", "jumlah", "amount due")
    private val TAX_WORDS = listOf("vat", "tax", "kdv", "topkdv", "mwst", "ust", "steuer", "iva", "tva", "siret", "p iva", "partita iva", "cnpj", "icms", "nif", "cif", "ppn", "npwp", "vergi no", "vergi dairesi", "mersis")
    private val OFFICIAL_STRONG = listOf(
        "insurance policy", "birth certificate", "marriage certificate", "power of attorney", "tax return", "medical report", "lab results", "sigorta police", "tapu senedi", "vekaletname", "vergi levhasi",
        "dogum belgesi", "ikametgah", "adli sicil", "ogrenci belgesi", "tahlil sonuc", "saglik raporu", "kira sozlesme", "is sozlesme", "garanti belges", "e devlet",
        "versicherungsschein", "geburtsurkunde", "steuerbescheid", "mietvertrag", "arbeitsvertrag", "arztbrief", "poliza de seguro", "acta de nacimiento", "certificado de nacimiento", "contrato de trabajo", "contrato de alquiler",
        "police d assurance", "acte de naissance", "avis d imposition", "contrat de travail", "contrat de location", "polizza assicurativa", "certificato di nascita", "contratto di lavoro", "contratto di locazione",
        "apolice de seguro", "certidao de nascimento", "contrato de aluguel", "polis asuransi", "akta kelahiran", "surat perjanjian",
    )
    private val OFFICIAL_WEAK = listOf("contract", "agreement", "sozlesme", "vertrag", "contrato", "contrat", "contratto", "kontrak", "certificate", "diploma", "sertifika", "zeugnis", "certificado", "certificat", "certificato", "ijazah", "recete", "prescription", "rezept", "receta", "ordonnance", "ricetta", "receita")
    private val SIGNED_WORDS = listOf("signature", "signed", "imza", "kase", "taraflar", "unterschrift", "firma", "signataire", "assinatura", "tanda tangan", "notary", "noter", "notar", "notario", "notaire", "notaio", "dr", "hospital", "hastane", "university", "universite")

    private val NAMES_ANY_ALPHABET = listOf(
        DocumentKind.ID to listOf("паспорт", "удостоверение", "جواز", "هوية", "بطاقة"),
        DocumentKind.BANK to listOf("выписка", "платеж", "كشف حساب", "حوالة"),
        DocumentKind.TRAVEL to listOf("посадочный", "билет", "تذكرة"),
        DocumentKind.RECEIPT to listOf("чек", "счет", "счёт", "квитанция", "накладная", "فاتورة", "إيصال"),
        DocumentKind.OFFICIAL to listOf("договор", "справка", "полис", "عقد", "شهادة"),
    )

    /** Languages written in another alphabet than Latin. */
    private val OTHER_ALPHABETS = setOf(
        "ru", "uk", "be", "bg", "sr", "mk", "kk", "ky", "mn", "tg", "el", "ar", "fa", "ur", "ps", "ug", "ckb", "he", "iw", "yi", "hi", "bn", "mr", "ne", "pa", "gu", "ta", "te", "kn", "ml", "si", "or", "as",
        "th", "lo", "km", "my", "ka", "hy", "am", "ti", "zh", "ja", "ko", "yue",
    )
}
