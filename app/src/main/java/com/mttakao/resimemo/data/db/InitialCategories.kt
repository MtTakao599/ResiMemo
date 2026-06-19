package com.mttakao.resimemo.data.db

import com.mttakao.resimemo.data.db.entity.CategoryEntity

data class CategorySeed(
    val name: String,
    val children: List<CategorySeed> = emptyList()
)

object InitialCategories {
    private fun leaf(name: String) = CategorySeed(name)

    private fun mid(name: String, vararg children: String) =
        CategorySeed(name, children.map(::CategorySeed))

    val tree: List<CategorySeed> = listOf(
        CategorySeed(
            name = "収入",
            children = listOf(
                mid("給与", "給与"),
                mid("年金", "年金"),
                mid("副収入", "アプリ収益", "開発支援", "その他副収入"),
                mid("その他", "その他収入")
            )
        ),
        CategorySeed(
            name = "食費",
            children = listOf(
                mid(
                    "食材",
                    "野菜",
                    "肉",
                    "魚",
                    "卵・乳製品",
                    "豆腐・大豆製品",
                    "米・パン・麺",
                    "調味料",
                    "飲料",
                    "惣菜",
                    "冷凍食品",
                    "菓子",
                    "その他食材"
                )
            )
        ),
        CategorySeed(
            name = "外食",
            children = listOf(
                mid(
                    "外食",
                    "レストラン",
                    "カフェ",
                    "居酒屋",
                    "ファストフード",
                    "弁当・テイクアウト",
                    "その他外食"
                )
            )
        ),
        CategorySeed(
            name = "日用品",
            children = listOf(
                mid(
                    "消耗品",
                    "洗剤",
                    "紙類",
                    "衛生用品",
                    "台所用品",
                    "掃除用品",
                    "その他消耗品"
                ),
                mid(
                    "家庭用品",
                    "キッチン用品",
                    "収納用品",
                    "電池・電球",
                    "その他家庭用品"
                )
            )
        ),
        CategorySeed(
            name = "医療",
            children = listOf(
                mid("医療", "病院", "歯科", "薬", "検査", "その他医療")
            )
        ),
        CategorySeed(
            name = "交通",
            children = listOf(
                mid(
                    "公共交通",
                    "電車",
                    "バス",
                    "タクシー",
                    "新幹線",
                    "飛行機",
                    "フェリー",
                    "その他公共交通"
                ),
                mid(
                    "その他交通",
                    "駐輪場",
                    "レンタサイクル",
                    "その他交通"
                )
            )
        ),
        CategorySeed(
            name = "車関連",
            children = listOf(
                mid("燃料", "ガソリン", "軽油", "その他燃料"),
                mid(
                    "通行・駐車",
                    "高速料金",
                    "有料道路",
                    "駐車場",
                    "コインパーキング"
                ),
                mid(
                    "維持費",
                    "車検",
                    "点検",
                    "修理",
                    "オイル交換",
                    "タイヤ",
                    "洗車",
                    "カー用品",
                    "その他維持費"
                ),
                mid(
                    "保険・税金",
                    "自動車保険",
                    "自動車税",
                    "重量税",
                    "その他車両税金"
                ),
                mid("利用サービス", "レンタカー", "カーシェア", "ロードサービス"),
                mid("その他", "その他車関連")
            )
        ),
        CategorySeed(
            name = "通信",
            children = listOf(
                mid("通信", "携帯電話", "インターネット", "郵便", "その他通信")
            )
        ),
        CategorySeed(
            name = "住居",
            children = listOf(
                mid("住居", "家賃", "管理費", "修繕", "家具", "家電", "その他住居")
            )
        ),
        CategorySeed(
            name = "水道光熱",
            children = listOf(
                mid("水道光熱", "電気", "ガス", "水道", "その他光熱")
            )
        ),
        CategorySeed(
            name = "娯楽",
            children = listOf(
                mid("娯楽", "ゲーム", "映画", "書籍", "音楽", "旅行", "イベント", "その他娯楽")
            )
        ),
        CategorySeed(
            name = "衣服",
            children = listOf(
                mid("衣服", "衣類", "靴", "バッグ", "クリーニング", "その他衣服")
            )
        ),
        CategorySeed(
            name = "交際",
            children = listOf(
                mid("交際", "贈答", "飲み会", "家族", "冠婚葬祭", "その他交際")
            )
        ),
        CategorySeed(
            name = "美容・理容",
            children = listOf(
                mid(
                    "理美容",
                    "美容院",
                    "理容室",
                    "カット",
                    "カラー・パーマ",
                    "その他理美容"
                ),
                mid(
                    "化粧品",
                    "化粧品",
                    "スキンケア",
                    "ヘアケア",
                    "その他化粧品"
                )
            )
        ),
        CategorySeed(
            name = "教育・学習",
            children = listOf(
                mid("学校", "授業料", "教材", "給食", "その他学校"),
                mid("学習", "書籍", "講座", "資格", "その他学習")
            )
        ),
        CategorySeed(
            name = "ペット",
            children = listOf(
                mid("ペット用品", "フード", "トイレ用品", "その他用品"),
                mid("医療", "動物病院", "薬", "その他医療"),
                mid("その他", "その他ペット")
            )
        ),
        CategorySeed(
            name = "行政・手続き",
            children = listOf(
                mid(
                    "証明書",
                    "住民票",
                    "印鑑証明",
                    "戸籍",
                    "課税・納税証明",
                    "その他証明書"
                ),
                mid("役所手続き", "申請手数料", "交付手数料", "その他手続き"),
                mid("マイナンバー", "マイナンバーカード", "電子証明書", "その他マイナンバー")
            )
        ),
        CategorySeed(
            name = "金融・手数料",
            children = listOf(
                mid("手数料", "ATM手数料", "振込手数料", "口座手数料", "その他手数料")
            )
        ),
        CategorySeed(
            name = "税金・保険",
            children = listOf(
                mid("税金", "住民税", "所得税", "固定資産税", "その他税金"),
                mid("保険", "生命保険", "医療保険", "自動車保険", "その他保険")
            )
        ),
        CategorySeed(
            name = "借入返済",
            children = listOf(
                mid(
                    "返済",
                    "カードローン",
                    "リボ払い",
                    "住宅ローン",
                    "自動車ローン",
                    "その他返済"
                )
            )
        ),
        CategorySeed(
            name = "調整",
            children = listOf(
                mid("値引・割引", "値引・割引", "クーポン", "ポイント利用", "チケット利用"),
                mid("調整", "端数調整", "その他調整")
            )
        ),
        CategorySeed(
            name = "その他",
            children = listOf(
                mid("その他", "その他")
            )
        )
    )

    val majorNames: List<String> = tree.map { it.name }

    /** 標準カテゴリの葉ノードのフルパス一覧（テスト・検証用） */
    fun leafFullPaths(): List<String> {
        val paths = mutableListOf<String>()
        fun walk(seeds: List<CategorySeed>, ancestors: List<String>) {
            seeds.forEach { seed ->
                val path = ancestors + seed.name
                if (seed.children.isEmpty()) {
                    paths += path.joinToString(" > ")
                } else {
                    walk(seed.children, path)
                }
            }
        }
        walk(tree, emptyList())
        return paths
    }

    /** @deprecated Use [tree] via [CategorySeeder] */
    @Deprecated("Use CategorySeeder.ensureSeeded")
    fun toEntities(): List<CategoryEntity> = tree.mapIndexed { index, seed ->
        CategoryEntity(
            name = seed.name,
            parentId = null,
            sortOrder = index,
            isActive = true
        )
    }
}
