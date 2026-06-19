# Play Console 内部テスト アップロード準備（v0.9.0）

## リリース情報

| 項目 | 値 |
|------|-----|
| versionName | 0.9.0 |
| versionCode | 7 |
| AAB | `app/build/outputs/bundle/release/app-release.aab` |
| applicationId | com.mttakao.resimemo |

## ストア掲載

| 項目 | ファイル / URL |
|------|----------------|
| 短い説明 | `play-store/short_description.txt` |
| 詳細説明 | `play-store/full_description.txt` |
| リリースノート | `play-store/release_notes_0.9.0.txt` |
| アイコン | `play-store/icon_512.png` |
| フィーチャーグラフィック | `play-store/feature_graphic_1024x500.png` |
| プライバシーポリシー | https://mttakao599.github.io/ResiMemo-site/privacy.html |
| サポート URL | https://mttakao599.github.io/ResiMemo-site/ |
| 問い合わせ | https://github.com/MtTakao599/ResiMemo-site/issues |

## 参考ドキュメント

- `play-store/data_safety_memo.md` — データセーフティ入力用
- `play-store/screenshot_plan.md` — スクリーンショット計画
- `play-store/screenshot_sample_data.md` — サンプルデータ
- `play-store/store_listing_checklist.md` — 掲載チェックリスト

## Play Console 操作手順（内部テスト）

1. Play Console → レシメモ → **テスト** → **内部テスト**
2. **新しいリリースを作成**
3. `app-release.aab` をアップロード
4. リリース名: `0.9.0 (7)` 等
5. リリースノート: `release_notes_0.9.0.txt` の内容を貼り付け
6. **ストアの掲載情報** で短い説明・詳細説明・グラフィックを設定
7. **アプリのコンテンツ** → データセーフティ（`data_safety_memo.md` 参照）
8. テスターを追加 → レビュー → 公開

## release ビルドで非表示になるもの

- 設定 > 開発者向け（OCRデバッグ、AI endpoint/token/timeout、HTTP AI解析）
- AI JSON 取り込みの debugDetail
- OCR 画面の AI 解析進捗（フィルタ済み）

## release ビルドで表示されるもの

- AIでレシート登録（相談文コピー・貼り付け取り込み）
- レシート撮影 / 写真読み込み / 手入力
- 収入・固定費・定期収入
- カレンダー / 月別集計 / 検索
- バックアップ・復元 / アプリロック / テーマ
- 開発支援リンク
