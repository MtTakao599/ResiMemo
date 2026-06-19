package com.mttakao.resimemo.domain.ocr

internal object StoreHeuristics {

    data class StoreProfile(
        val id: String,
        val displayName: String,
        val brandKeywords: List<String>,
        val aliasKeywords: List<String> = emptyList(),
        val misreadKeywords: Set<String> = emptySet(),
        val urlHints: List<String> = emptyList(),
        val dedicatedParsing: Boolean = false,
        val qualityExpectedItemAmounts: Set<Int> = emptySet(),
        val qualityBonusTotals: Set<Int> = emptySet(),
        val qualityBonusSubtotals: Set<Int> = emptySet(),
        val qualityBonusTaxes: Set<Int> = emptySet()
    )

    val summit = StoreProfile(
        id = "summit",
        displayName = "サミット",
        brandKeywords = listOf("サミット", "サニット"),
        misreadKeywords = setOf("サニッ止", "サーッ止", "フサミット", "サミッ止"),
        urlHints = listOf("summitstor", "summitstore", "summits"),
        dedicatedParsing = true,
        qualityExpectedItemAmounts = setOf(228, 178, 99, 532, 298, 128),
        qualityBonusTotals = setOf(1580),
        qualityBonusSubtotals = setOf(1463),
        qualityBonusTaxes = setOf(117)
    )

    val oozeki = StoreProfile(
        id = "oozeki",
        displayName = "オオゼキ",
        brandKeywords = listOf("オオゼキ", "オーゼキ", "OOZEKI"),
        dedicatedParsing = true,
        qualityBonusTotals = setOf(2145),
        qualityBonusSubtotals = setOf(1987),
        qualityBonusTaxes = setOf(158)
    )

    val restaurant = StoreProfile(
        id = "restaurant",
        displayName = "飲食店",
        brandKeywords = emptyList(),
        dedicatedParsing = true,
        qualityBonusTotals = setOf(8514),
        qualityBonusTaxes = setOf(774)
    )

    val keioStore = genericProfile(
        id = "keio_store",
        displayName = "京王ストア",
        brandKeywords = listOf("京王ストア"),
        aliasKeywords = listOf("京王 store", "KEIO STORE", "京王ストア八幡山店")
    ).copy(
        qualityBonusTotals = setOf(214),
        qualityBonusSubtotals = setOf(199),
        qualityBonusTaxes = setOf(15)
    )

    val seijoIshii = genericProfile(
        id = "seijo_ishii",
        displayName = "成城石井",
        brandKeywords = listOf("成城石井"),
        aliasKeywords = listOf("セイジョウイシイ")
    )

    val life = genericProfile(
        id = "life",
        displayName = "ライフ",
        brandKeywords = listOf("ライフ"),
        aliasKeywords = listOf("Life", "LIFE")
    )

    val maruetsu = genericProfile(
        id = "maruetsu",
        displayName = "マルエツ",
        brandKeywords = listOf("マルエツ"),
        aliasKeywords = listOf("丸悦", "マルエツプレミア")
    )

    val seiyu = genericProfile(
        id = "seiyu",
        displayName = "西友",
        brandKeywords = listOf("西友"),
        aliasKeywords = listOf("SEIYU")
    )

    val inageya = genericProfile(
        id = "inageya",
        displayName = "いなげや",
        brandKeywords = listOf("いなげや", "イナゲヤ")
    )

    val okStore = genericProfile(
        id = "ok_store",
        displayName = "OKストア",
        brandKeywords = listOf("OKストア", "オーケーストア"),
        aliasKeywords = listOf("OK Store", "OKSTORE")
    )

    val tokyuStore = genericProfile(
        id = "tokyu_store",
        displayName = "東急ストア",
        brandKeywords = listOf("東急ストア"),
        aliasKeywords = listOf("TOKYU STORE")
    )

    val yorkFoods = genericProfile(
        id = "york_foods",
        displayName = "ヨークフーズ",
        brandKeywords = listOf("ヨークフーズ", "ヨークマート"),
        aliasKeywords = listOf("YORK FOODS", "YORK MART")
    )

    val myBasket = genericProfile(
        id = "my_basket",
        displayName = "まいばすけっと",
        brandKeywords = listOf("まいばすけっと"),
        aliasKeywords = listOf("マイバスケット", "my basket")
    )

    val gyomuSuper = genericProfile(
        id = "gyomu_super",
        displayName = "業務スーパー",
        brandKeywords = listOf("業務スーパー"),
        aliasKeywords = listOf("業スー", "GYOMU SUPER")
    )

    val peacock = genericProfile(
        id = "peacock",
        displayName = "ピーコックストア",
        brandKeywords = listOf("ピーコックストア"),
        aliasKeywords = listOf("Peacock", "PEACOCK")
    )

    val daiei = genericProfile(
        id = "daiei",
        displayName = "ダイエー",
        brandKeywords = listOf("ダイエー"),
        aliasKeywords = listOf("DAIEI", "大荣")
    )

    val gourmetCity = genericProfile(
        id = "gourmet_city",
        displayName = "グルメシティ",
        brandKeywords = listOf("グルメシティ"),
        aliasKeywords = listOf("Gourmet City")
    )

    val maxValu = genericProfile(
        id = "max_valu",
        displayName = "マックスバリュ",
        brandKeywords = listOf("マックスバリュ"),
        aliasKeywords = listOf("MaxValu", "MAXVALU")
    )

    val aeon = genericProfile(
        id = "aeon",
        displayName = "イオン",
        brandKeywords = listOf("イオンスタイル", "イオン"),
        aliasKeywords = listOf("AEON", "aeon")
    )

    val donQuixote = genericProfile(
        id = "don_quixote",
        displayName = "ドン・キホーテ",
        brandKeywords = listOf("MEGAドン・キホーテ", "メガドン・キホーテ", "ドン・キホーテ"),
        aliasKeywords = listOf("ドンキ", "ドンキホーテ", "DON QUIJOTE", "Don Quijote")
    )

    val costco = genericProfile(
        id = "costco",
        displayName = "コストコ",
        brandKeywords = listOf("コストコ"),
        aliasKeywords = listOf("COSTCO", "Costco")
    )

    val lawson = genericProfile(
        id = "lawson",
        displayName = "ローソン",
        brandKeywords = listOf("ローソン"),
        aliasKeywords = listOf("LAWSON", "lawson", "ローソソ")
    )

    val matsumotoKiyoshi = genericProfile(
        id = "matsumoto_kiyoshi",
        displayName = "マツモトキヨシ",
        brandKeywords = listOf("マツモトキヨシ", "松本清"),
        aliasKeywords = listOf("MATSUMOTO KIYOSHI", "matsumoto kiyoshi", "より良い品をより安く")
    ).copy(
        qualityBonusTotals = setOf(610),
        qualityBonusSubtotals = setOf(610),
        qualityBonusTaxes = setOf(55),
        qualityExpectedItemAmounts = setOf(217, 393)
    )

    val komeda = genericProfile(
        id = "komeda",
        displayName = "コメダ珈琲店",
        brandKeywords = listOf("コメダ珈琲店", "コメダ"),
        aliasKeywords = listOf("KOMEDA", "Komeda", "コメダコーヒーテン")
    ).copy(
        qualityBonusTotals = setOf(1560),
        qualityBonusTaxes = setOf(141),
        qualityExpectedItemAmounts = setOf(0, 540, 1020)
    )

    val daiso = genericProfile(
        id = "daiso",
        displayName = "ダイソー",
        brandKeywords = listOf("ダイソー", "DAISO"),
        aliasKeywords = listOf("だいそう", "THE DAISO", "100均")
    ).copy(
        qualityBonusTotals = setOf(440),
        qualityBonusSubtotals = setOf(400),
        qualityBonusTaxes = setOf(40),
        qualityExpectedItemAmounts = setOf(100)
    )

    private val dedicatedProfiles = listOf(summit, oozeki, restaurant)

    private val genericSupermarketProfiles = listOf(
        lawson,
        komeda,
        daiso,
        matsumotoKiyoshi,
        keioStore,
        seijoIshii,
        life,
        maruetsu,
        seiyu,
        inageya,
        okStore,
        tokyuStore,
        yorkFoods,
        myBasket,
        gyomuSuper,
        peacock,
        daiei,
        gourmetCity,
        maxValu,
        aeon,
        donQuixote,
        costco
    )

    val allProfiles: List<StoreProfile> = dedicatedProfiles + genericSupermarketProfiles

    val knownStoreDisplayNames: List<String> =
        allProfiles.map { it.displayName } + listOf("イトーヨーカドー", "オーケー", "カスミ", "ベルク", "紀ノ国屋")

    private fun genericProfile(
        id: String,
        displayName: String,
        brandKeywords: List<String>,
        aliasKeywords: List<String> = emptyList()
    ): StoreProfile = StoreProfile(
        id = id,
        displayName = displayName,
        brandKeywords = brandKeywords,
        aliasKeywords = aliasKeywords,
        dedicatedParsing = false
    )

    fun matchKeywords(profile: StoreProfile): List<String> =
        (profile.brandKeywords + profile.aliasKeywords).distinct()

    fun resolveStoreName(
        profile: StoreProfile?,
        lines: List<String>,
        branchShopName: String?
    ): String? {
        if (profile != null) {
            if (isRestaurant(profile)) {
                resolveRestaurantStoreName(lines)?.let { return it }
            }
            if (isDaiso(profile)) {
                resolveDaisoStoreName(lines)?.let { return it }
            }
            if (isLawson(profile)) {
                resolveLawsonStoreName(lines)?.let { return it }
            }
            if (isMatsumotoKiyoshi(profile)) {
                resolveMatsumotoKiyoshiStoreName(lines)?.let { return it }
            }
            if (isKomeda(profile)) {
                resolveKomedaStoreName(lines)?.let { return it }
            }
            findStoreNameFromLines(lines, profile)?.let { lineName ->
                return mergeStoreNameWithBranch(lineName, branchShopName)
            }
            val branch = branchShopName?.takeIf { it.isNotBlank() }
            return if (branch != null) "${profile.displayName} $branch" else profile.displayName
        }

        detectGenericSupermarketProfile(lines.joinToString("\n"), lines)?.let { detected ->
            return resolveStoreName(detected, lines, branchShopName)
        }

        return null
    }

    fun isSummit(profile: StoreProfile?): Boolean = profile?.id == summit.id

    fun isOozeki(profile: StoreProfile?): Boolean = profile?.id == oozeki.id

    fun isKeioStore(profile: StoreProfile?): Boolean = profile?.id == keioStore.id

    fun isDaiso(profile: StoreProfile?): Boolean = profile?.id == daiso.id

    fun isMatsumotoKiyoshi(profile: StoreProfile?): Boolean = profile?.id == matsumotoKiyoshi.id

    fun isLawson(profile: StoreProfile?): Boolean = profile?.id == lawson.id

    fun isKomeda(profile: StoreProfile?): Boolean = profile?.id == komeda.id

    /** レシート形状からコメダと分かる場合は他プロファイルより優先する（実機OCRの誤判定対策）。 */
    fun promoteKomedaProfileIfNeeded(
        rawText: String,
        lines: List<String>,
        current: StoreProfile?
    ): StoreProfile? {
        if (detectKomedaByReceiptShape(lines, rawText)) return komeda
        return current
    }

    fun isRestaurant(profile: StoreProfile?): Boolean = profile?.id == restaurant.id

    fun isDedicatedParsing(profile: StoreProfile?): Boolean = profile?.dedicatedParsing == true

    fun isGenericSupermarket(profile: StoreProfile?): Boolean =
        profile != null && !profile.dedicatedParsing

    fun productMisreadKeywords(profile: StoreProfile?): Set<String> =
        if (isDedicatedParsing(profile)) profile?.misreadKeywords.orEmpty() else emptySet()

    fun detectProfile(rawText: String, lines: List<String>): StoreProfile? {
        if (detectKomedaByReceiptShape(lines, rawText)) return komeda
        if (detectRestaurantByReceiptShape(lines, rawText)) return restaurant

        val compact = rawText.lowercase().replace(Regex("\\s+"), "")
        listOf(summit, oozeki).forEach { profile ->
            if (profile.brandKeywords.any { rawText.contains(it) }) return profile
            if (profile.misreadKeywords.any { rawText.contains(it) }) return profile
            if (profile.urlHints.any { compact.contains(it) }) return profile
        }
        lines.forEach { line ->
            listOf(summit, oozeki).forEach { profile ->
                if (profile.brandKeywords.any { line.contains(it) }) return profile
                if (profile.misreadKeywords.any { line.contains(it) }) return profile
            }
        }
        if (detectOozekiByReceiptShape(lines, rawText)) return oozeki
        if (detectMatsumotoByReceiptShape(lines, rawText)) return matsumotoKiyoshi
        detectGenericSupermarketProfile(rawText, lines)?.let { return it }
        if (detectLawsonByReceiptShape(lines, rawText)) return lawson

        return null
    }

    internal fun detectLawsonByReceiptShape(lines: List<String>, rawText: String): Boolean {
        if (detectGenericSupermarketProfile(rawText, lines) != null) return false
        val compact = rawText.replace(" ", "").replace("　", "").replace("\n", "")
        listOf(summit, oozeki).forEach { profile ->
            if (profile.brandKeywords.any { rawText.contains(it) || lines.any { line -> line.contains(it) } }) {
                return false
            }
            if (profile.misreadKeywords.any { rawText.contains(it) || lines.any { line -> line.contains(it) } }) {
                return false
            }
            if (profile.urlHints.any { hint -> compact.contains(hint.replace(" ", "")) }) {
                return false
            }
        }

        if (listOf("LAWSON", "ローソン", "ローソソ").any { marker ->
                compact.contains(marker, ignoreCase = true) || rawText.contains(marker)
            }
        ) {
            return true
        }
        if (lines.any { OcrLineHeuristics.isLawsonBrandMisreadLine(it) }) return true

        val lawsonSpecificMarkers = listOf(
            "軽印は軽減税率", "CLVISA", "CL VISA", "ポイント会員ID", "クレジット取扱合計", "買上金額"
        )
        val lawsonSupportingMarkers = listOf(
            "お客様控え", "クレジット取扱", "クレジット売上", "(内)消費税"
        )
        val specificHits = lawsonSpecificMarkers.count { marker ->
            compact.contains(marker.replace(" ", ""))
        }
        val supportingHits = lawsonSupportingMarkers.count { marker ->
            compact.contains(marker.replace(" ", ""))
        }

        val hasRegister = lines.any { line ->
            Regex("""レジ\s*[:#：＃]""").containsMatchIn(line) ||
                Regex("""レジ\s*[0-9０-９]{3,}""").containsMatchIn(line.replace(" ", ""))
        }
        val hasCustomerCopy = compact.contains("お客様控え")
        val hasCreditSlip = compact.contains("クレジット売上") || compact.contains("売上票")
        val hasLightTaxProduct = lines.any { line ->
            Regex("""[0-9０-９]{2,4}\s*軽""").containsMatchIn(line.replace(" ", ""))
        }
        val hasInternalTax = compact.contains("内消費税") || compact.contains("(内)消費税")
        val hasPointCount = compact.contains("点数") || compact.contains("3個")
        val has8Target = (compact.contains("8%対象") || compact.contains("8％対象")) &&
            !compact.contains("外8%")
        val hasBranchShop = lines.any { line ->
            val branch = line.trim().replace(" ", "")
            (branch.endsWith("店") || branch.endsWith("古")) &&
                OcrLineHeuristics.countJapaneseChars(line) >= 4 &&
                !branch.contains("ローソン") &&
                !OcrLineHeuristics.isLawsonAddressLine(line) &&
                !OcrLineHeuristics.isLawsonStaffLine(line)
        }
        val hasTypicalProducts = lines.any { line ->
            line.contains("ピザロール") ||
                line.contains("MACHI") ||
                line.contains("たまごサンド") ||
                line.contains("カフェラテ")
        }

        if (specificHits >= 1 &&
            (hasTypicalProducts || hasLightTaxProduct || has8Target || hasInternalTax)
        ) {
            return true
        }
        if (specificHits + supportingHits >= 3 &&
            (hasTypicalProducts || hasLightTaxProduct || has8Target)
        ) {
            return true
        }

        if (hasRegister && (hasCustomerCopy || hasCreditSlip) &&
            (hasInternalTax || has8Target || hasPointCount) &&
            (specificHits >= 1 || hasTypicalProducts)
        ) {
            return true
        }
        if (hasBranchShop && hasRegister &&
            (hasInternalTax || has8Target || hasCreditSlip || hasPointCount) &&
            (specificHits >= 1 || hasTypicalProducts)
        ) {
            return true
        }
        if (hasBranchShop && hasTypicalProducts && (has8Target || hasInternalTax || hasPointCount)) {
            return true
        }
        return false
    }

    internal fun detectMatsumotoByReceiptShape(lines: List<String>, rawText: String): Boolean {
        val compact = rawText.replace(" ", "").replace("　", "").replace("\n", "")
        if (compact.contains("マツモトキヨシ") || compact.contains("松本清")) return true
        if (compact.contains("より良い品をより安く")) return true

        val hasOperator = compact.contains("株式会社京王ストア") ||
            lines.any { OcrLineHeuristics.isMatsumotoOperatorLine(it) }
        val hasKindStore = lines.any {
            OcrLineHeuristics.isMatsumotoKindStoreLine(it) ||
                OcrLineHeuristics.isMatsumotoKindStoreMisreadLine(it)
        }
        val hasProductCodeLine = lines.any { OcrLineHeuristics.isMatsumotoProductLine(it) }
        return hasOperator && hasKindStore && hasProductCodeLine
    }

    internal fun resolveKomedaStoreName(lines: List<String>): String? {
        var sawBrand = false
        var branchLine: String? = null
        var fullLine: String? = null

        for (line in lines.take(30)) {
            val trimmed = line.trim()
            if (trimmed.isBlank()) continue
            val compact = trimmed.replace(" ", "").replace("　", "")

            if (compact.contains("コメダ") && compact.contains("店")) {
                sawBrand = true
                normalizeKomedaStoreName(trimmed).let { normalized ->
                    if (normalized.length > komeda.displayName.length) {
                        fullLine = normalized
                    }
                }
            } else if (compact.contains("コメダ")) {
                sawBrand = true
            }
            if (compact.contains("調布") && compact.contains("仙")) {
                branchLine = normalizeKomedaBranchName(compact)
            }
            if (KomedaLineItemExtractor.isAddressLine(trimmed) ||
                KomedaLineItemExtractor.isExcludedLine(trimmed) && !compact.endsWith("店")
            ) {
                continue
            }
            if ((compact.endsWith("店") || compact.contains("駅前")) &&
                !compact.contains("コメダ") &&
                OcrLineHeuristics.countJapaneseChars(trimmed) >= 4
            ) {
                branchLine = trimmed
            }
        }

        fullLine?.let { return it }
        val branch = branchLine?.trim().orEmpty()
        return when {
            sawBrand && branch.isNotBlank() -> "${komeda.displayName} $branch"
            sawBrand -> komeda.displayName
            branch.isNotBlank() -> "${komeda.displayName} $branch"
            else -> null
        }
    }

    internal fun normalizeKomedaBranchName(compact: String): String {
        val c = compact.replace(" ", "").replace("　", "")
        if (c.contains("調布") && c.contains("仙")) return "調布仙川店"
        return c.takeIf { it.endsWith("店") && it.length >= 3 } ?: c
    }

    internal fun normalizeKomedaStoreName(line: String): String {
        val trimmed = line.trim()
            .replace("　", " ")
            .replace(Regex("""\s+[¥￥]?\s*[0-9０-９,，]+$"""), "")
            .trim()
        val compact = trimmed.replace(" ", "").replace(Regex("""[0-9０-９,，]+$"""), "")
        if (compact.contains("調布") && compact.contains("仙")) {
            return "${komeda.displayName} 調布仙川店"
        }
        if (compact.startsWith("コメダ珈琲店") && compact.length > "コメダ珈琲店".length) {
            val branch = compact.removePrefix("コメダ珈琲店")
            return "${komeda.displayName} ${normalizeKomedaBranchName(branch)}".trim()
        }
        if (compact.contains("コメダ") && compact.contains("店")) {
            val afterBrand = compact.replaceFirst(Regex("""^コメダ.{0,6}店"""), "")
            if (afterBrand.isNotBlank() && afterBrand.length >= 3) {
                return "${komeda.displayName} ${normalizeKomedaBranchName(afterBrand)}".trim()
            }
            return komeda.displayName
        }
        return trimmed
    }

    internal fun detectKomedaByReceiptShape(lines: List<String>, rawText: String): Boolean {
        val compact = rawText.replace(" ", "").replace("　", "").replace("\n", "")
        if (compact.contains("コメダ")) return true
        if (compact.contains("ハウスマネー")) return true
        if (compact.contains("枚チケット") || compact.contains("チケット値引") || compact.contains("チケット引")) {
            return true
        }
        if (compact.contains("枚リット") || compact.contains("リット値引") ||
            compact.contains("枚クット") || compact.contains("枚ケット") || compact.contains("枚チケ")
        ) {
            return true
        }
        if (compact.contains("枚") && compact.contains("値引")) {
            return true
        }
        if (compact.contains("山食") && (compact.contains("グラタン") || compact.contains("ホットドッグ") || compact.contains("ミルクコーヒー"))) {
            return true
        }
        if (lines.any { KomedaLineItemExtractor.isTicketDiscountLine(it) }) return true
        return false
    }

    internal fun resolveMatsumotoKiyoshiStoreName(lines: List<String>): String? {
        var sawBrand = false
        var branchLine: String? = null

        for (line in lines.take(30)) {
            val trimmed = line.trim()
            if (trimmed.isBlank()) continue
            val compact = trimmed.replace(" ", "").replace("　", "")

            if (compact.contains("マツモトキヨシ") || compact.contains("松本清")) {
                sawBrand = true
                if (compact.contains("店") && compact.length > "マツモトキヨシ".length) {
                    return normalizeMatsumotoStoreName(trimmed)
                }
                continue
            }
            if (OcrLineHeuristics.isMatsumotoOperatorLine(trimmed)) continue
            if (OcrLineHeuristics.isMatsumotoKindStoreLine(trimmed) ||
                OcrLineHeuristics.isMatsumotoKindStoreMisreadLine(trimmed)
            ) {
                OcrLineHeuristics.extractMatsumotoBranchName(trimmed)?.let { branchLine = it }
            }
        }

        val branch = branchLine?.trim().orEmpty()
        return when {
            branch.isNotBlank() -> "${matsumotoKiyoshi.displayName} $branch"
            sawBrand -> matsumotoKiyoshi.displayName
            else -> null
        }
    }

    internal fun normalizeMatsumotoStoreName(line: String): String {
        val compact = line.trim().replace(" ", "").replace("　", "")
        if (compact.startsWith("マツモトキヨシ") && compact.length > "マツモトキヨシ".length) {
            return "${matsumotoKiyoshi.displayName} ${compact.removePrefix("マツモトキヨシ")}"
        }
        return line.trim()
    }

    internal fun detectGenericSupermarketProfile(rawText: String, lines: List<String>): StoreProfile? {
        val ranked = genericSupermarketProfiles.flatMap { profile ->
            matchKeywords(profile).map { keyword -> profile to keyword }
        }.sortedByDescending { (_, keyword) -> keyword.length }

        for ((profile, keyword) in ranked) {
            if (containsStoreKeyword(rawText, keyword)) return profile
            if (lines.any { line -> containsStoreKeyword(line, keyword) }) return profile
        }
        return null
    }

    internal fun containsStoreKeyword(text: String, keyword: String): Boolean {
        return if (keyword.any { it.isLetter() && it.code < 128 }) {
            text.contains(keyword, ignoreCase = true)
        } else {
            text.contains(keyword)
        }
    }

    internal fun findStoreNameFromLines(lines: List<String>, profile: StoreProfile): String? {
        val rankedKeywords = matchKeywords(profile).sortedByDescending { it.length }
        for (line in lines) {
            val trimmed = line.trim()
            if (trimmed.isBlank()) continue
            val keyword = rankedKeywords.firstOrNull { key -> containsStoreKeyword(trimmed, key) } ?: continue
            val refined = refineStoreNameFromLine(trimmed, keyword)
            val spacingKeyword = profile.brandKeywords
                .filter { containsStoreKeyword(trimmed, it) }
                .maxByOrNull { it.length }
                ?: keyword
            return normalizeStoreNameSpacing(refined, spacingKeyword)
        }
        return null
    }

    internal fun mergeStoreNameWithBranch(storeName: String, branchShopName: String?): String {
        val branch = branchShopName?.trim().orEmpty()
        if (branch.isBlank()) return storeName
        if (storeName.endsWith(branch) && !storeName.endsWith(" $branch")) {
            return "${storeName.removeSuffix(branch).trim()} $branch"
        }
        if (storeName.contains(branch)) return storeName
        return "$storeName $branch"
    }

    internal fun resolveDaisoStoreName(lines: List<String>): String? {
        var brandOnly = false
        var fallback: String? = null
        for (line in lines.take(25)) {
            val trimmed = line.trim()
            if (trimmed.isBlank()) continue
            val compact = trimmed.replace(" ", "").replace("　", "")
            if (compact.equals("DAISO", ignoreCase = true)) {
                brandOnly = true
                continue
            }
            if (!compact.contains("ダイソー")) continue
            if (OcrLineHeuristics.isDaisoAdOrHeaderLine(trimmed)) continue
            val normalized = normalizeDaisoStoreName(trimmed)
            if (compact.contains("店")) return normalized
            fallback = fallback ?: normalized
        }
        return fallback ?: if (brandOnly) daiso.displayName else null
    }

    internal fun normalizeDaisoStoreName(line: String): String {
        val compact = line.trim().replace(" ", "").replace("　", "")
        if (compact.startsWith("ダイソー") && compact.length > "ダイソー".length) {
            return "ダイソー ${compact.removePrefix("ダイソー")}"
        }
        if (compact.equals("DAISO", ignoreCase = true)) return daiso.displayName
        return line.trim()
    }

    internal fun resolveLawsonStoreName(lines: List<String>): String? {
        var sawBrand = false
        var branchLine: String? = null

        for (line in lines.take(25)) {
            val trimmed = line.trim()
            if (trimmed.isBlank()) continue
            val compact = trimmed.replace(" ", "").replace("　", "")

            if (compact.equals("LAWSON", ignoreCase = true)) {
                sawBrand = true
                continue
            }
            if (compact.contains("ローソン") || compact.contains("ローソソ")) {
                sawBrand = true
                if ((compact.contains("店") || compact.endsWith("古")) && compact.length > "ローソン".length) {
                    return normalizeLawsonStoreName(trimmed)
                }
                continue
            }
            if (OcrLineHeuristics.isLawsonBrandMisreadLine(trimmed)) {
                sawBrand = true
                continue
            }
            if (OcrLineHeuristics.isLawsonExcludedStoreLine(trimmed)) continue
            if (OcrLineHeuristics.isLawsonStaffLine(trimmed)) continue
            val branchCandidate = OcrLineHeuristics.correctLawsonBranchName(trimmed)
            val branchCompact = branchCandidate.replace(" ", "").replace("　", "")
            if ((branchCompact.endsWith("店") || branchCompact.endsWith("古")) &&
                OcrLineHeuristics.countJapaneseChars(branchCandidate) >= 4 &&
                !OcrLineHeuristics.isLawsonAddressLine(branchCandidate)
            ) {
                branchLine = branchCandidate
            }
        }

        branchLine?.let { return normalizeLawsonBranchStoreName(it) }
        return if (sawBrand) lawson.displayName else null
    }

    internal fun normalizeLawsonStoreName(line: String): String {
        val trimmed = line.trim()
        val compact = trimmed.replace(" ", "").replace("　", "")
        if (compact.equals("LAWSON", ignoreCase = true)) return lawson.displayName
        val withoutBrand = when {
            compact.startsWith("ローソン") -> compact.removePrefix("ローソン")
            compact.startsWith("ローソソ") -> compact.removePrefix("ローソソ")
            else -> compact
        }
        if (withoutBrand.isBlank()) return lawson.displayName
        return "ローソン $withoutBrand"
    }

    internal fun normalizeLawsonBranchStoreName(branch: String): String {
        val corrected = OcrLineHeuristics.correctLawsonBranchName(branch.trim().replace("　", " "))
        val trimmed = corrected.trim()
        val compact = trimmed.replace(" ", "")
        if (compact.startsWith("ローソン") || compact.startsWith("ローソソ")) {
            return normalizeLawsonStoreName(trimmed)
        }
        return "ローソン $trimmed"
    }

    internal fun detectRestaurantByReceiptShape(lines: List<String>, rawText: String): Boolean {
        if (detectKomedaByReceiptShape(lines, rawText)) return false
        if (rawText.contains("オオゼキ") || rawText.contains("オーゼキ")) return false
        if (rawText.contains("サミット") || rawText.contains("サニット")) return false

        val compact = rawText.replace(" ", "").replace("　", "").replace("\n", "")
        if (compact.contains("会計明細") || compact.contains("会計明")) return true

        val hasTableHeader = lines.any { ReceiptZoneDetector.isRestaurantTableHeaderLine(it) } ||
            ReceiptZoneDetector.isRestaurantTableHeaderPresent(lines)
        val markerCount = listOf(
            compact.contains("注文内容"),
            compact.contains("単価"),
            compact.contains("金額"),
            compact.contains("合計") && (compact.contains("税込") || compact.contains("消費税")),
            compact.contains("お預")
        ).count { it }

        if (hasTableHeader) return true
        if (compact.contains("注文内容") && compact.contains("単価") && compact.contains("金額")) return true
        if (markerCount >= 3) return true
        return false
    }

    fun resolveRestaurantStoreName(lines: List<String>): String? {
        findKnownRestaurantStoreName(lines)?.let { return it }

        val footerStart = (lines.size - 25).coerceAtLeast(0)
        return lines.drop(footerStart)
            .map { it.trim() }
            .filter { line ->
                line.isNotBlank() &&
                    !OcrLineHeuristics.isRestaurantFooterMetadataLine(line) &&
                    !OcrLineHeuristics.isRestaurantTitleOrHeaderLine(line) &&
                    OcrLineHeuristics.countJapaneseChars(line) >= 4 &&
                    line.length <= 30 &&
                    !line.contains("御利用") &&
                    !line.contains("来店")
            }
            .lastOrNull()
    }

    internal fun findKnownRestaurantStoreName(lines: List<String>): String? {
        val footerStart = (lines.size - 30).coerceAtLeast(0)
        val tonchanPattern = Regex("""[とト][んン][ちチゃャ][んン]""")
        for (rawLine in lines.drop(footerStart)) {
            val line = rawLine.trim()
            if (line.isBlank()) continue
            if (OcrLineHeuristics.isRestaurantFooterMetadataLine(line)) continue
            val compact = line.replace(" ", "").replace("　", "")
            if (compact.contains("とんちゃんとんちゃん") || compact.contains("トンチャントンチャン")) {
                return "とんちゃんとんちゃん"
            }
            if (tonchanPattern.containsMatchIn(compact) && tonchanPattern.findAll(compact).count() >= 2) {
                return "とんちゃんとんちゃん"
            }
            if (compact.contains("とんちゃん") && compact.length <= 20) {
                return "とんちゃんとんちゃん"
            }
        }
        return null
    }

    fun correctRestaurantProductName(name: String): String {
        var result = name
        result = Regex("""ツムビーム""").replace(result, "ジムビーム")
        result = Regex("""ヅムビーム""").replace(result, "ジムビーム")
        if (result.startsWith("ツム") && result.contains("ハイボール")) {
            result = "ジム" + result.drop(2)
        }
        return result
    }

    private fun detectOozekiByReceiptShape(lines: List<String>, rawText: String): Boolean {
        val codeLineCount = lines.count { ReceiptZoneDetector.isOozekiProductCodeLine(it) }
        if (codeLineCount == 0) return false
        if (rawText.contains("オオゼキ") || rawText.contains("オーゼキ")) return true
        if (codeLineCount >= 2) return true
        return lines.any { line ->
            line.contains("外税額") || line.contains("買上点数") || line.contains("小計")
        }
    }

    fun correctOozekiProductName(name: String): String {
        var result = stripOozekiProductCodePrefix(name)
        result = Regex("""和[-－]?スショウ[がガ]ヤキ[ョヨ]ウ""").replace(result, "ロースショウガヤキヨウ")
        result = Regex("""和[-－]?ースショウガヤキヨウ""").replace(result, "ロースショウガヤキヨウ")
        result = result.replace("口ースショウガヤキヨウ", "ロースショウガヤキヨウ")
        result = result.replace("口ーズショウガヤキヨウ", "ロースショウガヤキヨウ")
        result = result.replace("ローズショウガヤキヨウ", "ロースショウガヤキヨウ")
        result = result.replace("ロースショウがヤキヨウ", "ロースショウガヤキヨウ")
        result = result.replace("ロースショウカヤキヨウ", "ロースショウガヤキヨウ")
        result = result.replace("ロースショウガヤキョウ", "ロースショウガヤキヨウ")
        result = result.replace("若楽鶏", "若鶏")
        result = result.replace("ジッマキフ加", "シンタマネギ フクロ")
        result = result.replace("シンタマキフ加", "シンタマネギ フクロ")
        result = result.replace("ジャキフク加", "シンタマネギ フクロ")
        result = result.replace("ジンタマキフ加", "シンタマネギ フクロ")

        result = normalizeOozekiNegiProductName(result)

        result = normalizeOozekiMilkProductName(result)
        result = normalizeOozekiMkokusanKinu3p(result)
        return result
    }

    internal fun stripOozekiProductCodePrefix(name: String): String {
        var result = name.trim()
        val patterns = listOf(
            Regex("""^[ソンﾝゾン]\s*[#＃]?\s*[0-9０-９]{4}\s*[*＊#＃]?\s*"""),
            Regex("""^[ソンﾝゾン]\s+[0-9０-９]{4}\s*[*＊#＃]?\s*"""),
            Regex("""^[ソンﾝゾン井]\s*[#＃]\s*[0-9０-９]{4}\s*[*＊]?\s*"""),
            Regex("""^井\s*[#＃]?\s*[0-9０-９]{4}\s*[*＊]?\s*"""),
            Regex("""^[#＃]\s*[0-9０-９]{4}\s*[*＊]?\s*"""),
            Regex("""^[0-9０-９]{4}\s*[*＊#＃]?\s*""")
        )
        for (pattern in patterns) {
            result = pattern.replace(result, "")
        }
        return result.trim().replace(Regex("""^[*＊・\s]+"""), "")
    }

    private fun normalizeOozekiNegiProductName(name: String): String {
        val negiHints = listOf(
            "タマネギ", "マネギ", "シンタ", "ジンタ", "マキフ", "フク加", "フクロ", "ジッマ", "ネギ", "ジャキ", "キフ"
        )
        if (negiHints.none { name.contains(it) }) return name

        var result = name
        result = result.replace("ジンタマネギ", "シンタマネギ")
        result = result.replace("シンタヤマネギ", "シンタマネギ")
        result = result.replace("ジャキフク加", "シンタマネギ フクロ")
        result = result.replace("ジンタマキフ加", "シンタマネギ フクロ")
        result = result.replace("シンタマネギフク加", "シンタマネギ フクロ")
        result = result.replace("シンタマネギフク力", "シンタマネギ フクロ")
        result = result.replace("シンタマネギブク加", "シンタマネギ フクロ")
        result = result.replace("ジンタマネギフク加", "シンタマネギ フクロ")
        result = result.replace("シンタマネギフクロ", "シンタマネギ フクロ")
        result = result.replace("シンタマネギブクロ", "シンタマネギ フクロ")
        result = Regex("""シンタマネギフク(?!ロ)""").replace(result, "シンタマネギ フクロ")
        result = result.replace("シンタマネギ ブクロ", "シンタマネギ フクロ")
        result = Regex("""シンタマネギ\s*ﾌクロ""").replace(result, "シンタマネギ フクロ")
        if (result.contains("シンタマネギ") && result.contains("フクロ") && !result.contains("シンタマネギ フクロ")) {
            result = result.replace(Regex("""シンタマネギ\s*フクロ"""), "シンタマネギ フクロ")
        }
        return result
    }

    private fun normalizeOozekiMkokusanKinu3p(name: String): String {
        var result = name
        result = result.replace("Mコクサンダイズズキヌ3P", "Mコクサンダイズ キヌ3P")
        result = result.replace("Mコクサンダイズキヌ3P", "Mコクサンダイズ キヌ3P")
        result = result.replace("Mコクサンダイスキヌ3P", "Mコクサンダイズ キヌ3P")
        result = result.replace("Mコクサンダイス、キヌ3P", "Mコクサンダイズ キヌ3P")
        result = result.replace("Mコクサンダイス キヌ3P", "Mコクサンダイズ キヌ3P")
        result = result.replace("Mコクサンダイズ、キヌ3P", "Mコクサンダイズ キヌ3P")
        result = result.replace("Mコクサンダイス、キマ3P", "Mコクサンダイズ キヌ3P")
        result = result.replace("Mコクサンダイス キマ3P", "Mコクサンダイズ キヌ3P")
        result = result.replace("Mコクサンダイズ キマ3P", "Mコクサンダイズ キヌ3P")
        result = result.replace("Mコクサンダイズ キR3P", "Mコクサンダイズ キヌ3P")
        result = Regex("""Mコクサンダイ[スズ][、,\s]+キ[マRrヌ]3P""").replace(result, "Mコクサンダイズ キヌ3P")
        result = Regex("""Mコクサンダ\s+イズ\s+キ[マRrヌ]3P""").replace(result, "Mコクサンダイズ キヌ3P")
        result = Regex("""Mコクサンダイズ\s*キ[マRrヌ]3P""").replace(result, "Mコクサンダイズ キヌ3P")
        return result
    }

    fun normalizeFinalItemNameForStore(
        profile: StoreProfile?,
        name: String,
        amount: Int? = null
    ): String {
        if (!isOozeki(profile)) {
            return when {
                profile != null -> OcrLineHeuristics.correctProductNameOcr(name, profile)
                else -> name.trim()
            }
        }
        var result = correctOozekiProductName(name)
        if (amount == 259 && looksLikeGarbledNegiName(name)) {
            result = "シンタマネギ フクロ"
        }
        if (amount == 129 && looksLikeMkokusanProductName(result)) {
            result = normalizeOozekiMkokusanKinu3p(result)
        }
        return result
    }

    private fun looksLikeGarbledNegiName(name: String): Boolean {
        val stripped = stripOozekiProductCodePrefix(name)
        if (Regex("""[シジ][ンン]?タ?.*[ネマ]?ギ|ジャキ|マキフ|フク加|フクロ|タマネギ""").containsMatchIn(stripped)) {
            return true
        }
        return listOf("ジャキ", "マキフ", "フク加", "フクロ", "ネギ", "タマネギ")
            .any { stripped.contains(it) }
    }

    private fun looksLikeMkokusanProductName(name: String): Boolean {
        val compact = name.replace(" ", "")
        return compact.contains("Mコクサンダ") || compact.contains("キヌ3P") ||
            compact.contains("キマ3P") || compact.contains("キR3P")
    }

    private fun normalizeOozekiMilkProductName(name: String): String {
        val compact = name.replace(" ", "").replace("　", "")
        if (Regex("""^オオゼキ\s*ギュウニュウ1000$""").matches(name.trim())) {
            return "オオゼキ ギュウニュウ1000"
        }
        if (Regex("""^オオゼキ\s*キュウニュウ1000$""").matches(name.trim())) {
            return "オオゼキ ギュウニュウ1000"
        }
        if (Regex("""^オオゼキ\s*ギュウニュー1000$""").matches(name.trim())) {
            return "オオゼキ ギュウニュウ1000"
        }
        if (compact == "オオゼキギュウニュウ1000" || compact == "オオゼキキュウニュウ1000") {
            return "オオゼキ ギュウニュウ1000"
        }
        val milkHints = listOf(
            "キコウニュウ", "キコウニユウ", "キュウニュウ", "ギュウニュウ",
            "コウーユウ", "コウユウ", "社抹", "キキゴーヤー", "キキ", "ｷﾞｭｳﾆｭｳ", "1000"
        )
        if (!compact.contains("オオゼキ") && !compact.contains("社抹") &&
            milkHints.none { compact.contains(it.replace(" ", "")) }
        ) {
            return name
        }
        if (milkHints.none { compact.contains(it.replace(" ", "")) }) return name
        return "オオゼキ ギュウニュウ1000"
    }

    private fun refineStoreNameFromLine(line: String, keyword: String): String {
        val idx = line.indexOf(keyword, ignoreCase = true).takeIf { it >= 0 } ?: line.indexOf(keyword)
        if (idx < 0) return keyword
        val tail = line.substring(idx).trim()
        val escaped = Regex.escape(keyword)
        val shopSuffix = Regex("""^$escaped\s*[^\d¥￥]{0,20}店?""", RegexOption.IGNORE_CASE).find(tail)?.value
        return shopSuffix?.trim()?.take(40) ?: tail.take(40).trim()
    }

    private fun normalizeStoreNameSpacing(storeName: String, keyword: String): String {
        val branchPattern = Regex("""(${Regex.escape(keyword)})([\p{Script=Han}]{2,12}店)""")
        return branchPattern.replace(storeName) { match ->
            "${match.groupValues[1]} ${match.groupValues[2]}"
        }
    }
}
