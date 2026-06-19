package com.mttakao.resimemo.domain.ocr

import java.util.regex.Pattern

data class ParsedReceiptLine(
    val rawLine: String,
    val storeItemCode: String?,
    val taxType: String?,
    val nameRaw: String,
    val amount: Int
)

object ReceiptLineParser {
    private val matsumotoSpacedProductLinePattern = Pattern.compile(
        """^([0-9０-９]{3})\s+(.+?)\s+[¥￥]?\s*([0-9０-９,，]{2,5})\s*円?\s*$"""
    )
    private val matsumotoCompactProductLinePattern = Pattern.compile(
        """^([0-9０-９]{3})(.+?)([0-9０-９]{2,4})$"""
    )
    private val matsumotoTightYenProductLinePattern = Pattern.compile(
        """^([0-9０-９]{3})\s*(.+?)\s*[¥￥]\s*([0-9０-９,，]{2,5})\s*円?\s*$"""
    )

    private val storeItemLinePattern = Pattern.compile(
        """^([0-9０-９]{3,6})(軽|外|内)?\s*(.+?)\s*[¥￥]?\s*([0-9０-９,，.．]+)\s*円?\s*$"""
    )

    private val hashCodeItemLinePattern = Pattern.compile(
        """^(?:[ソンﾝゾン]?\s*井\s*[#＃]\s*|[ンソンﾝゾ]?[#＃]\s*)([0-9０-９]{4})\s*[*＊]?\s*(.+?)\s*[¥￥]?\s*([0-9０-９,，.．]+)\s*円?\s*$"""
    )

    private val iWellCodeItemLinePattern = Pattern.compile(
        """^井([0-9０-９]{4})\s+(.+?)\s*[¥￥]?\s*([0-9０-９,，.．]+)\s*円?\s*$"""
    )

    private val bareCodeItemLinePattern = Pattern.compile(
        """^([0-9０-９]{4})\s+(.+?)\s*[¥￥]?\s*([0-9０-９,，.．]+)\s*円?\s*$"""
    )

    private val starMarkItemLinePattern = Pattern.compile(
        """^[※＊]\s*([0-9０-９]{1,3})\s*(.+?)\s*[¥￥]?\s*([0-9０-９,，.．]+)\s*円?\s*$"""
    )

    private val hashMarkItemLinePattern = Pattern.compile(
        """^[#＃]\s*([0-9０-９]{1,3})\s*(.+?)\s*[¥￥]?\s*([0-9０-９,，.．]+)\s*円?\s*$"""
    )

    private val keioBareCodeItemLinePattern = Pattern.compile(
        """^([0-9０-９]{1,3})\s+(.+?)\s*[¥￥]?\s*([0-9０-９,，.．]+)\s*円?\s*$"""
    )

    private val keioNameAmountLinePattern = Pattern.compile(
        """^(.+?)\s+[¥￥]?\s*([0-9０-９,，.．]+)\s*円?\s*$"""
    )

    private val daisoProductLinePattern = Pattern.compile(
        """^(.+?)\s*[¥￥]?\s*([0-9０-９,，.．]+)\s*(外|内|軽)?\s*$"""
    )

    internal fun parseDaisoProductLine(
        line: String,
        amountParser: (String) -> Int?,
        profile: StoreHeuristics.StoreProfile?
    ): ParsedReceiptLine? {
        val trimmed = line.trim()
        if (trimmed.isEmpty()) return null
        if (OcrLineHeuristics.isDaisoAdOrHeaderLine(trimmed)) return null
        if (ReceiptZoneDetector.isDaisoSummaryStartLine(trimmed)) return null
        if (OcrLineHeuristics.isQuantityLine(trimmed)) return null

        val split = OcrLineHeuristics.splitDaisoItemLine(trimmed, profile) ?: return null
        val name = split.name ?: return null
        val amount = split.amount ?: return null
        if (name.length <= 1 || amount !in 1..99_999) return null
        if (!OcrLineHeuristics.isDaisoProductNameCandidate(name, trimmed)) return null

        return ParsedReceiptLine(
            rawLine = trimmed,
            storeItemCode = null,
            taxType = ReceiptItemTaxType.EXTERNAL,
            nameRaw = name,
            amount = amount
        )
    }

    internal fun parseMatsumotoProductLine(
        line: String,
        amountParser: (String) -> Int?,
        profile: StoreHeuristics.StoreProfile?
    ): ParsedReceiptLine? {
        if (!StoreHeuristics.isMatsumotoKiyoshi(profile)) return null
        val trimmed = line.trim()
        if (trimmed.isEmpty()) return null
        if (OcrLineHeuristics.isMatsumotoNonProductLine(trimmed)) return null

        val normalized = normalizeLine(trimmed)
        parseMatsumotoProductMatch(
            matcher = matsumotoSpacedProductLinePattern.matcher(normalized),
            rawLine = trimmed,
            amountParser = amountParser,
            profile = profile
        )?.let { return it }
        parseMatsumotoProductMatch(
            matcher = matsumotoTightYenProductLinePattern.matcher(normalized),
            rawLine = trimmed,
            amountParser = amountParser,
            profile = profile
        )?.let { return it }
        parseMatsumotoProductMatch(
            matcher = matsumotoCompactProductLinePattern.matcher(normalized),
            rawLine = trimmed,
            amountParser = amountParser,
            profile = profile
        )?.let { return it }
        return null
    }

    private fun parseMatsumotoProductMatch(
        matcher: java.util.regex.Matcher,
        rawLine: String,
        amountParser: (String) -> Int?,
        profile: StoreHeuristics.StoreProfile?
    ): ParsedReceiptLine? {
        if (!matcher.matches()) return null

        val code = normalizeDigitGroup(matcher.group(1).orEmpty())
        val name = matcher.group(2)?.trim().orEmpty()
            .replace(Regex("""\s+"""), " ")
        val amount = amountParser(matcher.group(3).orEmpty()) ?: return null
        if (name.length <= 1 || amount !in 1..99_999) return null
        if (!name.any { it.isLetter() || it in 'ぁ'..'ん' || it in 'ァ'..'ヶ' || it in '一'..'龥' }) {
            return null
        }

        return ParsedReceiptLine(
            rawLine = rawLine,
            storeItemCode = code.ifBlank { null },
            taxType = null,
            nameRaw = OcrLineHeuristics.cleanProductName(name, profile),
            amount = amount
        )
    }

    internal fun parseMatsumotoPartialProductLine(
        line: String,
        profile: StoreHeuristics.StoreProfile?
    ): ParsedReceiptLine? {
        if (!StoreHeuristics.isMatsumotoKiyoshi(profile)) return null
        val trimmed = line.trim()
        if (trimmed.isEmpty() || OcrLineHeuristics.isMatsumotoNonProductLine(trimmed)) return null
        if (parseMatsumotoProductLine(trimmed, OcrLineHeuristics::parseYenToken, profile) != null) {
            return null
        }

        val normalized = normalizeLine(trimmed)
            .replace(Regex("""[¥￥]\s*[0-9０-９,，]+$"""), "")
            .trim()
        val matcher = Regex("""^([0-9０-９]{3})\s*(.+)$""").find(normalized) ?: return null
        val code = normalizeDigitGroup(matcher.groupValues[1])
        val name = matcher.groupValues[2].trim().replace(Regex("""\s+"""), " ")
        if (name.length <= 1) return null
        if (Regex("""\d{4}年|\d{1,2}月|\d{1,2}日""").containsMatchIn(name)) return null
        if (!name.any { it.isLetter() || it in 'ぁ'..'ん' || it in 'ァ'..'ヶ' || it in '一'..'龥' }) {
            return null
        }

        return ParsedReceiptLine(
            rawLine = trimmed,
            storeItemCode = code.ifBlank { null },
            taxType = null,
            nameRaw = OcrLineHeuristics.cleanProductName(name, profile),
            amount = 0
        )
    }

    internal fun parseKeioProductLine(
        line: String,
        amountParser: (String) -> Int?,
        profile: StoreHeuristics.StoreProfile?
    ): ParsedReceiptLine? {
        val trimmed = line.trim()
        if (trimmed.isEmpty()) return null
        if (OcrLineHeuristics.isKeioAdOrHeaderLine(trimmed)) return null
        if (OcrLineHeuristics.isQuantityLine(trimmed)) return null

        val normalized = normalizeLine(trimmed)
        parseStarMarkLine(normalized, trimmed, amountParser, profile)?.let { return it }
        parseHashMarkLine(normalized, trimmed, amountParser, profile)?.let { return it }
        parseKeioBareCodeLine(normalized, trimmed, amountParser, profile)?.let { return it }
        parseKeioNameAmountLine(normalized, trimmed, amountParser, profile)?.let { return it }
        return null
    }

    fun parse(line: String, amountParser: (String) -> Int?): ParsedReceiptLine? =
        parse(line, amountParser, null)

    internal fun parse(
        line: String,
        amountParser: (String) -> Int?,
        profile: StoreHeuristics.StoreProfile?
    ): ParsedReceiptLine? {
        val trimmed = line.trim()
        if (trimmed.isEmpty()) return null
        if (OcrLineHeuristics.isQuantityLine(trimmed)) return null

        val normalized = normalizeLine(trimmed)
        parseStarMarkLine(normalized, trimmed, amountParser, profile)?.let { return it }
        parseHashCodeLine(normalized, trimmed, amountParser, profile)?.let { return it }
        parseIWellCodeLine(normalized, trimmed, amountParser, profile)?.let { return it }
        parseBareCodeLine(normalized, trimmed, amountParser, profile)?.let { return it }

        val matcher = storeItemLinePattern.matcher(normalized)
        if (!matcher.matches()) return null

        val code = normalizeDigitGroup(matcher.group(1).orEmpty())
        val taxSuffix = matcher.group(2)
        val name = matcher.group(3)?.trim().orEmpty()
            .replace(Regex("""\s+"""), " ")
            .replace('１', '1').replace('０', '0')
        val amount = amountParser(matcher.group(4).orEmpty()) ?: return null

        if (name.length <= 1 || amount !in 1..99_999) return null

        return ParsedReceiptLine(
            rawLine = trimmed,
            storeItemCode = code.ifBlank { null },
            taxType = ReceiptItemTaxType.fromCodeSuffix(taxSuffix),
            nameRaw = OcrLineHeuristics.cleanProductName(name, profile),
            amount = amount
        )
    }

    private fun parseHashMarkLine(
        normalized: String,
        rawLine: String,
        amountParser: (String) -> Int?,
        profile: StoreHeuristics.StoreProfile?
    ): ParsedReceiptLine? {
        val matcher = hashMarkItemLinePattern.matcher(normalized)
        if (!matcher.matches()) return null
        return buildCodeProductLine(
            rawLine = rawLine,
            code = normalizeDigitGroup(matcher.group(1).orEmpty()),
            nameRaw = matcher.group(2)?.trim().orEmpty(),
            amountToken = matcher.group(3).orEmpty(),
            amountParser = amountParser,
            profile = profile
        )
    }

    private fun parseKeioBareCodeLine(
        normalized: String,
        rawLine: String,
        amountParser: (String) -> Int?,
        profile: StoreHeuristics.StoreProfile?
    ): ParsedReceiptLine? {
        val matcher = keioBareCodeItemLinePattern.matcher(normalized)
        if (!matcher.matches()) return null
        if (ReceiptZoneDetector.isSummaryStartLine(rawLine)) return null
        return buildCodeProductLine(
            rawLine = rawLine,
            code = normalizeDigitGroup(matcher.group(1).orEmpty()),
            nameRaw = matcher.group(2)?.trim().orEmpty(),
            amountToken = matcher.group(3).orEmpty(),
            amountParser = amountParser,
            profile = profile
        )
    }

    private fun parseKeioNameAmountLine(
        normalized: String,
        rawLine: String,
        amountParser: (String) -> Int?,
        profile: StoreHeuristics.StoreProfile?
    ): ParsedReceiptLine? {
        if (!StoreHeuristics.isKeioStore(profile)) return null
        val matcher = keioNameAmountLinePattern.matcher(normalized)
        if (!matcher.matches()) return null
        if (ReceiptZoneDetector.isSummaryStartLine(rawLine)) return null
        val name = OcrLineHeuristics.cleanProductName(
            matcher.group(1)?.trim().orEmpty(),
            profile = profile
        )
        val amount = amountParser(matcher.group(2).orEmpty()) ?: return null
        if (name.length <= 1 || amount !in 1..99_999) return null
        if (OcrLineHeuristics.countJapaneseChars(name) < 2) return null
        if (!OcrLineHeuristics.isValidProductName(name)) return null
        return ParsedReceiptLine(
            rawLine = rawLine,
            storeItemCode = null,
            taxType = null,
            nameRaw = name,
            amount = amount
        )
    }

    private fun buildCodeProductLine(
        rawLine: String,
        code: String,
        nameRaw: String,
        amountToken: String,
        amountParser: (String) -> Int?,
        profile: StoreHeuristics.StoreProfile?
    ): ParsedReceiptLine? {
        val name = OcrLineHeuristics.cleanProductName(nameRaw, profile)
        val amount = amountParser(amountToken) ?: return null
        if (name.length <= 1 || amount !in 1..99_999) return null
        if (OcrLineHeuristics.countJapaneseChars(name) < 2) return null
        if (!OcrLineHeuristics.isValidProductName(name)) return null
        return ParsedReceiptLine(
            rawLine = rawLine,
            storeItemCode = code.ifBlank { null },
            taxType = null,
            nameRaw = name,
            amount = amount
        )
    }

    private fun parseStarMarkLine(
        normalized: String,
        rawLine: String,
        amountParser: (String) -> Int?,
        profile: StoreHeuristics.StoreProfile?
    ): ParsedReceiptLine? {
        val matcher = starMarkItemLinePattern.matcher(normalized)
        if (!matcher.matches()) return null

        val code = normalizeDigitGroup(matcher.group(1).orEmpty())
        val name = OcrLineHeuristics.cleanProductName(
            matcher.group(2)?.trim().orEmpty(),
            profile = profile
        )
        val amount = amountParser(matcher.group(3).orEmpty()) ?: return null
        if (name.length <= 1 || amount !in 1..99_999) return null

        return ParsedReceiptLine(
            rawLine = rawLine,
            storeItemCode = code.ifBlank { null },
            taxType = null,
            nameRaw = name,
            amount = amount
        )
    }

    private fun parseHashCodeLine(
        normalized: String,
        rawLine: String,
        amountParser: (String) -> Int?,
        profile: StoreHeuristics.StoreProfile?
    ): ParsedReceiptLine? {
        val matcher = hashCodeItemLinePattern.matcher(normalized)
        if (!matcher.matches()) return null

        val code = normalizeDigitGroup(matcher.group(1).orEmpty())
        val name = OcrLineHeuristics.cleanProductName(
            matcher.group(2)?.trim().orEmpty(),
            profile = profile
        )
        val amount = amountParser(matcher.group(3).orEmpty()) ?: return null
        if (name.length <= 1 || amount !in 1..99_999) return null

        return ParsedReceiptLine(
            rawLine = rawLine,
            storeItemCode = code.ifBlank { null },
            taxType = ReceiptItemTaxType.REDUCED,
            nameRaw = name,
            amount = amount
        )
    }

    private fun parseIWellCodeLine(
        normalized: String,
        rawLine: String,
        amountParser: (String) -> Int?,
        profile: StoreHeuristics.StoreProfile?
    ): ParsedReceiptLine? {
        val matcher = iWellCodeItemLinePattern.matcher(normalized)
        if (!matcher.matches()) return null

        val code = normalizeDigitGroup(matcher.group(1).orEmpty())
        val name = OcrLineHeuristics.cleanProductName(
            matcher.group(2)?.trim().orEmpty(),
            profile = profile
        )
        val amount = amountParser(matcher.group(3).orEmpty()) ?: return null
        if (name.length <= 1 || amount !in 1..99_999) return null

        return ParsedReceiptLine(
            rawLine = rawLine,
            storeItemCode = code.ifBlank { null },
            taxType = ReceiptItemTaxType.REDUCED,
            nameRaw = name,
            amount = amount
        )
    }

    private fun parseBareCodeLine(
        normalized: String,
        rawLine: String,
        amountParser: (String) -> Int?,
        profile: StoreHeuristics.StoreProfile?
    ): ParsedReceiptLine? {
        if (!ReceiptZoneDetector.isOozekiProductCodeLine(normalized)) return null
        val matcher = bareCodeItemLinePattern.matcher(normalized)
        if (!matcher.matches()) return null

        val code = normalizeDigitGroup(matcher.group(1).orEmpty())
        val name = OcrLineHeuristics.cleanProductName(
            matcher.group(2)?.trim().orEmpty(),
            profile = profile
        )
        val amount = amountParser(matcher.group(3).orEmpty()) ?: return null
        if (name.length <= 1 || amount !in 1..99_999) return null
        if (OcrLineHeuristics.countJapaneseChars(name) < 2) return null

        return ParsedReceiptLine(
            rawLine = rawLine,
            storeItemCode = code.ifBlank { null },
            taxType = ReceiptItemTaxType.REDUCED,
            nameRaw = name,
            amount = amount
        )
    }

    private fun normalizeLine(line: String): String {
        val builder = StringBuilder(line.length)
        line.forEach { ch ->
            builder.append(
                when (ch) {
                    '０' -> '0'; '１' -> '1'; '２' -> '2'; '３' -> '3'; '４' -> '4'
                    '５' -> '5'; '６' -> '6'; '７' -> '7'; '８' -> '8'; '９' -> '9'
                    '，' -> ','; '．' -> '.'; '￥' -> '¥'
                    else -> ch
                }
            )
        }
        return builder.toString()
    }

    private fun normalizeDigitGroup(value: String): String =
        value.map { ch ->
            when (ch) {
                '０' -> '0'; '１' -> '1'; '２' -> '2'; '３' -> '3'; '４' -> '4'
                '５' -> '5'; '６' -> '6'; '７' -> '7'; '８' -> '8'; '９' -> '9'
                else -> ch
            }
        }.joinToString("").filter { it.isDigit() }
}
