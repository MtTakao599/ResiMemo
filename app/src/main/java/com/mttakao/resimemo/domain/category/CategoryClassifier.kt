package com.mttakao.resimemo.domain.category

import com.mttakao.resimemo.domain.ocr.StoreHeuristics
import java.text.Normalizer

object CategoryClassifier {

    fun classify(
        productName: String,
        storeName: String,
        index: CategoryIndex,
        amount: Int? = null
    ): Long? {
        if (DiscountCategoryRules.matchesDiscountLine(productName, amount)) {
            return DiscountCategoryRules.resolveCategoryId(index, productName, amount)
        }
        inferAdministrativeProcedure(productName, index)?.let { categoryId ->
            return excludeIncomeCategory(categoryId, index)
        }
        val profile = StoreHeuristics.detectProfile(storeName, listOf(storeName))
        if (StoreHeuristics.isKomeda(profile) || storeName.contains("コメダ")) {
            return index.idOf("外食", "外食", "カフェ")
        }
        return excludeIncomeCategory(
            inferCategoryId(
                productName = productName,
                isRestaurantReceipt = StoreHeuristics.isRestaurant(profile),
                storeName = storeName,
                index = index
            ),
            index
        )
    }

    fun inferCategoryId(
        productName: String,
        isRestaurantReceipt: Boolean,
        storeName: String,
        index: CategoryIndex
    ): Long? {
        if (isRestaurantReceipt) {
            return inferRestaurantCategory(storeName, index)
        }
        inferAdministrativeProcedure(productName, index)?.let { return it }
        inferCarRelated(storeName, productName, index)?.let { return it }
        return inferFromProductName(productName, index)
    }

    internal fun inferCarRelated(
        storeName: String,
        productName: String,
        index: CategoryIndex
    ): Long? {
        val text = normalizeProductNameForClassification("$storeName $productName")
        if (text.isBlank()) return null

        if (matchesAny(text, HIGHWAY_TOLL_KEYWORDS)) {
            return index.idOf("車関連", "通行・駐車", "高速料金")
                ?: index.idOf("交通", "車・バイク", "高速料金")
        }
        if (matchesAny(text, PARKING_KEYWORDS)) {
            return index.idOf("車関連", "通行・駐車", "駐車場")
                ?: index.idOf("車関連", "通行・駐車", "コインパーキング")
                ?: index.idOf("交通", "車・バイク", "駐車場")
        }
        if (matchesAny(text, listOf("軽油"))) {
            return index.idOf("車関連", "燃料", "軽油")
                ?: index.idOf("車関連", "燃料", "ガソリン")
        }
        if (matchesAny(text, FUEL_KEYWORDS)) {
            return index.idOf("車関連", "燃料", "ガソリン")
                ?: index.idOf("交通", "車・バイク", "ガソリン")
        }
        return null
    }

    internal fun inferFromProductName(productName: String, index: CategoryIndex): Long? {
        val name = normalizeProductNameForClassification(productName)
        if (name.isBlank()) return null

        if (matchesAny(name, SOY_KEYWORDS)) {
            return index.idOf("食費", "食材", "豆腐・大豆製品")
        }
        if (matchesAny(name, DELI_KEYWORDS)) {
            return index.idOf("食費", "食材", "惣菜")
        }
        if (matchesAny(name, BEVERAGE_KEYWORDS)) {
            return index.idOf("食費", "食材", "飲料")
        }
        if (matchesAny(name, DAIRY_EGG_KEYWORDS)) {
            return index.idOf("食費", "食材", "卵・乳製品")
        }
        if (matchesAny(name, MEAT_KEYWORDS)) {
            return index.idOf("食費", "食材", "肉")
        }
        if (matchesAny(name, VEGETABLE_KEYWORDS) || isBroccoliName(name)) {
            return index.idOf("食費", "食材", "野菜")
        }
        if (matchesAny(name, KITCHEN_SUPPLY_KEYWORDS)) {
            return index.idOf("日用品", "家庭用品", "キッチン用品")
                ?: index.idOf("日用品", "消耗品", "キッチン用品")
        }
        if (matchesAny(name, CLEANING_SUPPLY_KEYWORDS)) {
            return index.idOf("日用品", "消耗品", "掃除用品")
        }
        if (matchesAny(name, OTHER_DAILY_KEYWORDS)) {
            return index.idOf("日用品", "消耗品", "その他消耗品")
                ?: index.idOf("日用品", "消耗品", "その他日用品")
        }
        return null
    }

    internal fun inferAdministrativeProcedure(productName: String, index: CategoryIndex): Long? {
        val name = normalizeProductNameForClassification(productName)
        if (name.isBlank()) return null

        if (matchesAny(name, RESIDENT_CERTIFICATE_KEYWORDS)) {
            return index.idOf("行政・手続き", "証明書", "住民票")
        }
        if (matchesAny(name, SEAL_CERTIFICATE_KEYWORDS)) {
            return index.idOf("行政・手続き", "証明書", "印鑑証明")
        }
        if (matchesAny(name, FAMILY_REGISTER_KEYWORDS)) {
            return index.idOf("行政・手続き", "証明書", "戸籍")
        }
        if (matchesAny(name, TAX_CERTIFICATE_KEYWORDS)) {
            return index.idOf("行政・手続き", "証明書", "課税・納税証明")
        }
        if (matchesAny(name, GENERIC_CERTIFICATE_KEYWORDS)) {
            return index.idOf("行政・手続き", "証明書", "その他証明書")
        }
        return null
    }

    internal fun inferRestaurantCategory(storeName: String, index: CategoryIndex): Long? {
        val store = storeName.trim()
        val minor = when {
            store.contains("居酒屋") -> "居酒屋"
            store.contains("カフェ") || store.contains("スターバックス") || store.contains("ドトール") -> "カフェ"
            store.contains("マクドナルド") || store.contains("モス") || store.contains("ケンタッキー") -> "ファストフード"
            store.contains("弁当") || store.contains("テイクアウト") || store.contains("持ち帰り") -> "弁当・テイクアウト"
            store.contains("レストラン") -> "レストラン"
            else -> "その他外食"
        }
        return index.idOf("外食", "外食", minor)
    }

    internal fun normalizeProductNameForClassification(name: String): String {
        var result = Normalizer.normalize(name.trim(), Normalizer.Form.NFKC)
        result = convertHalfWidthKatakanaToFullWidth(result)
        result = unifyKanaForMatching(result)
        return result
    }

    internal fun isBroccoliName(name: String): Boolean {
        val normalized = normalizeProductNameForClassification(name)
        val compact = normalized
            .replace("ッ", "")
            .replace("ツ", "")
            .replace("ー", "")
            .replace(" ", "")
            .replace("　", "")
        return BROCCOLI_ROOTS.any { root -> compact.contains(root) }
    }

    private fun matchesAny(text: String, keywords: List<String>): Boolean =
        keywords.any { keyword ->
            text.contains(normalizeProductNameForClassification(keyword))
        }

    private fun unifyKanaForMatching(text: String): String =
        text
            .replace('ツ', 'ッ')
            .replace('ｯ', 'ッ')

    private fun convertHalfWidthKatakanaToFullWidth(text: String): String {
        if (text.none { it.code in 0xFF61..0xFF9F }) return text
        val builder = StringBuilder(text.length)
        var index = 0
        while (index < text.length) {
            val ch = text[index]
            if (ch.code !in 0xFF61..0xFF9F) {
                builder.append(ch)
                index++
                continue
            }
            val next = text.getOrNull(index + 1)
            val converted = when {
                ch == 'ﾞ' && builder.isNotEmpty() -> {
                    builder[builder.lastIndex] = applyVoicedMark(builder[builder.lastIndex])
                    index += 1
                    continue
                }
                ch == 'ﾟ' && builder.isNotEmpty() -> {
                    builder[builder.lastIndex] = applySemiVoicedMark(builder[builder.lastIndex])
                    index += 1
                    continue
                }
                next == 'ﾞ' -> {
                    val base = halfWidthKatakanaToFullWidth(ch)
                    index += 2
                    applyVoicedMark(base)
                }
                next == 'ﾟ' -> {
                    val base = halfWidthKatakanaToFullWidth(ch)
                    index += 2
                    applySemiVoicedMark(base)
                }
                else -> {
                    index++
                    halfWidthKatakanaToFullWidth(ch)
                }
            }
            builder.append(converted)
        }
        return builder.toString()
    }

    private fun halfWidthKatakanaToFullWidth(ch: Char): Char = when (ch) {
        'ｦ' -> 'ヲ'
        'ｧ' -> 'ァ'
        'ｨ' -> 'ィ'
        'ｩ' -> 'ゥ'
        'ｪ' -> 'ェ'
        'ｫ' -> 'ォ'
        'ｬ' -> 'ャ'
        'ｭ' -> 'ュ'
        'ｮ' -> 'ョ'
        'ｯ' -> 'ッ'
        'ｰ' -> 'ー'
        'ｱ' -> 'ア'
        'ｲ' -> 'イ'
        'ｳ' -> 'ウ'
        'ｴ' -> 'エ'
        'ｵ' -> 'オ'
        'ｶ' -> 'カ'
        'ｷ' -> 'キ'
        'ｸ' -> 'ク'
        'ｹ' -> 'ケ'
        'ｺ' -> 'コ'
        'ｻ' -> 'サ'
        'ｼ' -> 'シ'
        'ｽ' -> 'ス'
        'ｾ' -> 'セ'
        'ｿ' -> 'ソ'
        'ﾀ' -> 'タ'
        'ﾁ' -> 'チ'
        'ﾂ' -> 'ツ'
        'ﾃ' -> 'テ'
        'ﾄ' -> 'ト'
        'ﾅ' -> 'ナ'
        'ﾆ' -> 'ニ'
        'ﾇ' -> 'ヌ'
        'ﾈ' -> 'ネ'
        'ﾉ' -> 'ノ'
        'ﾊ' -> 'ハ'
        'ﾋ' -> 'ヒ'
        'ﾌ' -> 'フ'
        'ﾍ' -> 'ヘ'
        'ﾎ' -> 'ホ'
        'ﾏ' -> 'マ'
        'ﾐ' -> 'ミ'
        'ﾑ' -> 'ム'
        'ﾒ' -> 'メ'
        'ﾓ' -> 'モ'
        'ﾔ' -> 'ヤ'
        'ﾕ' -> 'ユ'
        'ﾖ' -> 'ヨ'
        'ﾗ' -> 'ラ'
        'ﾘ' -> 'リ'
        'ﾙ' -> 'ル'
        'ﾚ' -> 'レ'
        'ﾛ' -> 'ロ'
        'ﾜ' -> 'ワ'
        'ﾝ' -> 'ン'
        else -> ch
    }

    private fun applyVoicedMark(ch: Char): Char = when (ch) {
        'ウ' -> 'ヴ'
        'カ' -> 'ガ'
        'キ' -> 'ギ'
        'ク' -> 'グ'
        'ケ' -> 'ゲ'
        'コ' -> 'ゴ'
        'サ' -> 'ザ'
        'シ' -> 'ジ'
        'ス' -> 'ズ'
        'セ' -> 'ゼ'
        'ソ' -> 'ゾ'
        'タ' -> 'ダ'
        'チ' -> 'ヂ'
        'ツ' -> 'ヅ'
        'テ' -> 'デ'
        'ト' -> 'ド'
        'ハ' -> 'バ'
        'ヒ' -> 'ビ'
        'フ' -> 'ブ'
        'ヘ' -> 'ベ'
        'ホ' -> 'ボ'
        else -> ch
    }

    private fun applySemiVoicedMark(ch: Char): Char = when (ch) {
        'ハ' -> 'パ'
        'ヒ' -> 'ピ'
        'フ' -> 'プ'
        'ヘ' -> 'ペ'
        'ホ' -> 'ポ'
        else -> ch
    }

    private val BROCCOLI_ROOTS = listOf(
        "ブロッコリ",
        "ブロコリ",
        "フロッコリ",
        "フロコリ"
    )

    private val MEAT_KEYWORDS = listOf("鶏", "豚", "牛", "肉", "ロース", "ささみ")
    private val VEGETABLE_KEYWORDS = listOf(
        "タマネギ", "玉ねぎ", "玉ネギ", "豆苗", "トマト", "にんじん", "人参",
        "ブロッコリー", "ﾌﾞﾛｯｺﾘｰ", "ブロツコリー", "フロッコリー", "フロツコリー",
        "野菜"
    )
    private val SOY_KEYWORDS = listOf("特濃調製豆乳", "調製豆乳", "豆乳", "豆腐", "大豆", "納豆")
    private val DAIRY_EGG_KEYWORDS = listOf("牛乳", "ヨーグルト", "チーズ", "バター", "たまご", "卵")
    private val DELI_KEYWORDS = listOf(
        "ピザロール", "たまごサンド", "玉子サンド", "卵サンド"
    )
    private val BEVERAGE_KEYWORDS = listOf(
        "MACHIアイスカフェラテ", "マチカフェ", "アイスカフェラテ", "カフェラテ"
    )
    private val KITCHEN_SUPPLY_KEYWORDS = listOf(
        "フリーザーバッグ", "保存バッグ", "ジップバッグ", "ラップ", "アルミホイル"
    )
    private val CLEANING_SUPPLY_KEYWORDS = listOf(
        "ウェットシート", "フローリングウェット", "掃除用", "クロス", "スポンジ"
    )
    private val OTHER_DAILY_KEYWORDS = listOf("ドアストッパー", "ストッパー")

    private val RESIDENT_CERTIFICATE_KEYWORDS = listOf(
        "住民票写し",
        "住民票の写し",
        "住民票"
    )
    private val SEAL_CERTIFICATE_KEYWORDS = listOf(
        "印鑑登録証明書",
        "印鑑登録証明",
        "印鑑証明"
    )
    private val FAMILY_REGISTER_KEYWORDS = listOf(
        "改製原戸籍",
        "戸籍謄本",
        "戸籍抄本",
        "除籍",
        "戸籍"
    )
    private val TAX_CERTIFICATE_KEYWORDS = listOf(
        "住民税証明",
        "所得証明",
        "納税証明",
        "非課税証明",
        "課税証明"
    )
    private val GENERIC_CERTIFICATE_KEYWORDS = listOf(
        "地方公共団体証明書代",
        "コンビニ交付",
        "証明書交付",
        "証明書発行",
        "行政証明",
        "自治体証明",
        "証明書代"
    )

    private val HIGHWAY_TOLL_KEYWORDS = listOf(
        "高速", "有料道路", "ETC", "首都高", "NEXCO"
    )
    private val PARKING_KEYWORDS = listOf(
        "駐車場", "パーキング", "コインパーキング", "タイムズ", "三井のリパーク"
    )
    private val FUEL_KEYWORDS = listOf(
        "ENEOS", "EneJet", "エネオス", "シンエネ", "SS", "サービスステーション",
        "ガソリン", "給油", "燃料", "セルフ"
    )

    private fun excludeIncomeCategory(categoryId: Long?, index: CategoryIndex): Long? =
        if (categoryId != null && index.isIncomeCategory(categoryId)) null else categoryId
}
