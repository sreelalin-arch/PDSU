package com.personal.digitalvault.analysis

import java.time.LocalDate

enum class SensitiveKind(val label: String) {
    AtmPin("an ATM or card PIN"),
    Cvv("a card CVV code"),
    Otp("a one-time password (OTP)"),
    Password("a password or login credentials")
}

data class Analysis(
    val text: String,
    val folderName: String,
    val typeLabel: String?,
    val confident: Boolean,
    val holderName: String?,
    val issueDay: Long?,
    val expiryDay: Long?,
    val suggestedName: String
)

object DocumentAnalyzer {
    private val I = RegexOption.IGNORE_CASE

    // ---------- safety screening ----------
    private val atmPin = Regex(
        """\b(?:atm|debit|credit|card|m-?pin|t-?pin|banking)\s*pin\b\D{0,12}\d{4,6}\b""", I
    )
    // Exactly four digits, so six-digit postal PIN codes in addresses are not caught.
    private val barePin = Regex("""\bpin(?:\s*(?:no\.?|number|code))?\s*[:=\-]\s*\d{4}\b""", I)
    private val cvv = Regex("""\b(?:cvv2?|cvc2?|security\s*code)\b\D{0,10}\d{3,4}\b""", I)
    private val otp = Regex(
        """\b(?:otp|one[\s-]*time[\s-]*(?:password|pin|passcode))\b\D{0,15}\d{4,8}\b""", I
    )
    private val otpAfter = Regex(
        """\b\d{4,8}\s+is\s+(?:your|the)\s+(?:otp|one[\s-]*time)""", I
    )
    private val password = Regex(
        """\b(?:password|passwd|pwd|passcode)\b\s*[:=]\s*(?=\S*[A-Za-z0-9])\S{4,}""", I
    )

    /** Returns what kind of banking secret the text appears to hold, or null if it looks safe. */
    fun findSensitive(text: String): SensitiveKind? = when {
        atmPin.containsMatchIn(text) || barePin.containsMatchIn(text) -> SensitiveKind.AtmPin
        cvv.containsMatchIn(text) -> SensitiveKind.Cvv
        otp.containsMatchIn(text) || otpAfter.containsMatchIn(text) -> SensitiveKind.Otp
        password.containsMatchIn(text) -> SensitiveKind.Password
        else -> null
    }

    // ---------- classification ----------
    private class Rule(
        val folder: String,
        val label: String,
        val strong: List<String>,
        val weak: List<String> = emptyList()
    )

    private val rules = listOf(
        Rule("Personal Identity", "Aadhaar card",
            listOf("aadhaar", "aadhar", "uidai", "unique identification authority"),
            listOf("government of india", "enrolment", "vid")),
        Rule("Personal Identity", "PAN card",
            listOf("permanent account number", "income tax department"), listOf("pan")),
        Rule("Personal Identity", "Passport",
            listOf("passport", "p<ind", "republic of india"),
            listOf("nationality", "place of birth", "date of expiry")),
        Rule("Personal Identity", "Voter ID",
            listOf("election commission", "electors photo identity", "epic"), listOf("elector")),
        Rule("Vehicle Documents", "Driving licence",
            listOf("driving licence", "driving license", "licence to drive", "transport department"),
            listOf("dl no", "valid till", "cov", "non-transport")),
        Rule("Vehicle Documents", "Vehicle registration",
            listOf("registration certificate", "chassis", "engine no", "vehicle class"),
            listOf("regn", "fuel", "owner name")),
        Rule("Insurance", "Insurance policy",
            listOf("policy number", "policy no", "premium", "insured", "sum assured", "sum insured", "insurance"),
            listOf("nominee", "claim", "coverage", "renewal", "hospital", "family floater")),
        Rule("Education", "Education certificate",
            listOf("university", "marksheet", "mark sheet", "grade card", "transcript", "examination"),
            listOf("degree", "marks", "semester", "roll no", "candidate", "board")),
        Rule("Employment", "Employment document",
            listOf("offer letter", "appointment letter", "salary slip", "payslip", "experience certificate", "relieving"),
            listOf("employee", "designation", "ctc", "joining", "employer")),
        Rule("Financial Documents", "Bank or tax document",
            listOf("statement of account", "account statement", "ifsc", "income tax return", "itr", "form 16", "loan"),
            listOf("bank", "account number", "balance", "transaction", "debit", "credit", "assessment year")),
        Rule("Property Documents", "Property document",
            listOf("sale deed", "survey no", "title deed", "encumbrance", "patta", "property tax", "sub registrar"),
            listOf("land", "village", "taluk", "plot", "schedule")),
        Rule("Medical Documents", "Medical record",
            listOf("prescription", "diagnosis", "patient", "discharge summary", "laboratory"),
            listOf("hospital", "doctor", "tablet", "blood", "medical")),
        Rule("Family Documents", "Family document",
            listOf("birth certificate", "marriage certificate", "death certificate", "ration card"),
            listOf("registrar of births", "bride", "groom", "family")),
        Rule("Government Documents", "Government certificate",
            listOf("income certificate", "caste certificate", "domicile", "nativity", "community certificate",
                "tahsildar", "village officer", "e-district"),
            listOf("government of kerala", "revenue")),
        Rule("Certificates", "Certificate",
            listOf("certificate of", "this is to certify", "hereby certify"),
            listOf("certificate", "awarded"))
    )

    private val panPattern = Regex("""\b[A-Z]{5}\d{4}[A-Z]\b""")
    private val aadhaarPattern = Regex("""\b\d{4}\s?\d{4}\s?\d{4}\b""")

    private fun hit(haystack: String, keyword: String): Boolean =
        Regex("(?<![a-z0-9])" + Regex.escape(keyword) + "(?![a-z0-9])").containsMatchIn(haystack)

    fun analyze(rawText: String, fileName: String): Analysis {
        val text = rawText.trim()
        val base = fileName.substringBeforeLast('.')
        val hay = (text + "\n" + base.replace(Regex("[_\\-.]+"), " ")).lowercase()

        val scores = rules.associateWith { r ->
            var s = 0
            var strongHit = false
            r.strong.forEach { if (hit(hay, it)) { s += 3; strongHit = true } }
            r.weak.forEach { if (hit(hay, it)) s += 1 }
            if (r.label == "Aadhaar card" && strongHit && aadhaarPattern.containsMatchIn(text)) s += 1
            if (r.label == "PAN card" && panPattern.containsMatchIn(text)) s += 4
            s
        }
        val sorted = scores.entries.sortedByDescending { it.value }
        val top = sorted[0]
        val second = sorted[1]
        val identified = top.value >= 3
        val folder = if (identified) top.key.folder else "Other Documents"
        val label = if (identified) top.key.label else null
        val confident = top.value >= 6 && top.value - second.value >= 3

        val holder = findHolder(text)
        val (issue, expiry) = findDates(text)

        val cleanBase = base.replace(Regex("_+"), " ").trim().ifEmpty { "Document" }
        val suggested = when {
            label != null && text.isNotBlank() ->
                holder?.split(" ")?.firstOrNull()?.let { "$label – $it" } ?: label
            else -> cleanBase
        }
        return Analysis(text, folder, label, confident, holder, issue, expiry, suggested)
    }

    // ---------- holder name ----------
    private val labelled = Regex(
        """(?im)^\s*(full\s+name|name\s+of\s+[a-z ]{3,20}|[a-z]+'?s?\s+name|name)\s*[:\-]\s*([A-Za-z][A-Za-z .']{2,40})\s*$"""
    )
    private val surnameLine = Regex("""(?im)^\s*surname\s*[:\-]?\s*([A-Za-z][A-Za-z .']{1,30})\s*$""")
    private val givenLine = Regex("""(?im)^\s*given\s*names?(?:\(s\))?\s*[:\-]?\s*([A-Za-z][A-Za-z .']{1,30})\s*$""")
    private val notOwner = listOf("father", "mother", "husband", "wife", "spouse", "guardian", "nominee", "relation", "bank", "company", "hospital")
    private val notAName = listOf("india", "government", "authority", "republic", "department", "limited", "university")

    private fun cleanName(v: String): String? {
        val t = v.trim().replace(Regex("\\s+"), " ").trimEnd('.', '-', ' ')
        val low = t.lowercase()
        val words = t.split(" ")
        if (t.length < 3 || words.size > 5 || notAName.any { low.contains(it) }) return null
        return words.joinToString(" ") { w -> w.lowercase().replaceFirstChar { it.uppercase() } }
    }

    fun findHolder(text: String): String? {
        val sur = surnameLine.find(text)?.groupValues?.get(1)
        val giv = givenLine.find(text)?.groupValues?.get(1)
        if (sur != null && giv != null) cleanName("$giv $sur")?.let { return it }
        for (m in labelled.findAll(text)) {
            val label = m.groupValues[1].lowercase()
            if (notOwner.any { label.contains(it) }) continue
            cleanName(m.groupValues[2])?.let { return it }
        }
        return null
    }

    /** Finds the person (by id) whose name best matches the holder name, if it's clear-cut. */
    fun matchOwner(holder: String?, people: List<Pair<Long, String>>): Long? {
        if (holder == null) return null
        val h = holder.lowercase().split(Regex("[^a-z]+")).filter { it.length > 1 }.toSet()
        if (h.isEmpty()) return null
        val scored = people.map { (id, name) ->
            val n = name.lowercase().split(Regex("[^a-z]+")).filter { it.length > 1 }.toSet()
            val common = h.intersect(n).size
            val score = if (n.isEmpty() || common == 0) 0.0 else common.toDouble() / minOf(h.size, n.size)
            id to score
        }.sortedByDescending { it.second }
        val best = scored.firstOrNull() ?: return null
        val next = scored.getOrNull(1)?.second ?: 0.0
        return if (best.second >= 0.6 && best.second > next) best.first else null
    }

    // ---------- dates ----------
    private val months = mapOf(
        "jan" to 1, "feb" to 2, "mar" to 3, "apr" to 4, "may" to 5, "jun" to 6,
        "jul" to 7, "aug" to 8, "sep" to 9, "oct" to 10, "nov" to 11, "dec" to 12
    )
    private class Found(val index: Int, val date: LocalDate)

    private val expiryKw = Regex(
        """(?:expir|valid\s*(?:till|until|upto|up\s*to|to|thru)|due\s*date|renewal|policy\s*end|end\s*date)""", I
    )
    private val issueKw = Regex(
        """(?:date\s*of\s*issue|issued|issue\s*date|date\s*of\s*registration|registration\s*date|start\s*date|commenc|effective|w\.?e\.?f|dated)""", I
    )
    private val toTail = Regex("""\bto\s*[:\-]?\s*$""", I)
    private val fromTail = Regex("""\bfrom\s*[:\-]?\s*$""", I)
    private val periodTail = Regex("""\bperiod\s*[:\-]?\s*$""", I)
    private val dobKw = Regex("""(?:birth|\bdob\b)""", I)

    private fun findDates(text: String): Pair<Long?, Long?> {
        val found = mutableListOf<Found>()
        fun add(index: Int, y: Int, m: Int, d: Int) {
            try {
                if (y in 1990..2100) found.add(Found(index, LocalDate.of(y, m, d)))
            } catch (e: Exception) {
                // not a real date
            }
        }
        Regex("""\b(\d{1,2})[/\-.](\d{1,2})[/\-.](\d{4})\b""").findAll(text).forEach { m ->
            var d = m.groupValues[1].toInt()
            var mo = m.groupValues[2].toInt()
            if (mo > 12 && d <= 12) { val t = d; d = mo; mo = t }
            add(m.range.first, m.groupValues[3].toInt(), mo, d)
        }
        Regex("""\b(\d{4})-(\d{2})-(\d{2})\b""").findAll(text).forEach { m ->
            add(m.range.first, m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt())
        }
        Regex("""\b(\d{1,2})(?:st|nd|rd|th)?[\s\-]+([A-Za-z]{3,9})\.?[\s,\-]+(\d{4})\b""").findAll(text).forEach { m ->
            val mo = months[m.groupValues[2].take(3).lowercase()]
            if (mo != null) add(m.range.first, m.groupValues[3].toInt(), mo, m.groupValues[1].toInt())
        }
        found.sortBy { it.index }

        val issues = mutableListOf<LocalDate>()
        val expiries = mutableListOf<LocalDate>()
        found.forEachIndexed { i, f ->
            val lineStart = text.lastIndexOf('\n', f.index - 1) + 1
            val ctx = text.substring(maxOf(lineStart, f.index - 50), f.index)
            val prevOnLine = i > 0 && found[i - 1].index >= lineStart
            when {
                dobKw.containsMatchIn(ctx) -> Unit
                expiryKw.containsMatchIn(ctx) -> expiries.add(f.date)
                toTail.containsMatchIn(ctx) && prevOnLine -> expiries.add(f.date)
                issueKw.containsMatchIn(ctx) -> issues.add(f.date)
                fromTail.containsMatchIn(ctx) || periodTail.containsMatchIn(ctx) -> issues.add(f.date)
                else -> Unit
            }
        }
        val issue = issues.minOrNull()
        val expiry = expiries.filter { issue == null || it.isAfter(issue) }.maxOrNull()
        return Pair(issue?.toEpochDay(), expiry?.toEpochDay())
    }
}
