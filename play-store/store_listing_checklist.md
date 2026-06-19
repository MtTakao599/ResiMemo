# Play Console ストア掲載チェックリスト（ResiMemo v0.9.0）

## 基本情報

- [ ] **アプリ名**: レシメモ
- [ ] **短い説明**: `play-store/short_description.txt`（80文字以内）
- [ ] **詳細説明**: `play-store/full_description.txt`
- [ ] **デフォルト言語**: 日本語

## グラフィック

- [ ] **アプリアイコン**: `play-store/icon_512.png`（512×512、透過なし、角丸・影なし）
- [ ] **フィーチャーグラフィック**: `play-store/feature_graphic_1024x500.png`（1024×500、透過なし）
- [ ] **スクリーンショット**: `screenshot_plan.md` に従って撮影・アップロード（最低2枚）

## URL・連絡先

- [ ] **プライバシーポリシーURL**: https://mttakao599.github.io/ResiMemo-site/privacy.html
- [ ] **サポートURL（任意）**: https://mttakao599.github.io/ResiMemo-site/
- [ ] **サポートメール（任意）**: Play公開前に必要なら設定（現状 GitHub Issues 運用）

## データセーフティ

- [ ] データ収集: 最小限（端末内保存中心）
- [ ] データ共有: 外部AIへの自動送信なし（ユーザー貼り付けのみ）
- [ ] 暗号化: 端末内DB（Room）
- [ ] データ削除: アプリアンインストールで削除可能
- [ ] プライバシーポリシーURLを Play Console に登録

## アプリの分類

- [ ] **カテゴリ**: ファイナンス（Finance）または ライフスタイル（Lifestyle）
- [ ] **対象年齢**: 全年齢（Everyone）想定
- [ ] **広告**: なし
- [ ] **アプリ内購入**: なし

## 権限説明（AndroidManifest 準拠）

アプリが要求する権限を Play Console の「アプリのコンテンツ」で説明:

| 権限 | 用途 |
|------|------|
| CAMERA | レシート撮影 |
| READ_MEDIA_IMAGES / READ_EXTERNAL_STORAGE | 写真からレシート読み込み |
| USE_BIOMETRIC / USE_FINGERPRINT | アプリロック（任意） |
| INTERNET | なし（オフライン中心）※要確認 |

※ 実際の Manifest を確認し、使用している権限のみ記載すること。

## リリース

- [ ] **versionName**: 0.9.0
- [ ] **versionCode**: 7
- [ ] **release AAB**: `app/build/outputs/bundle/release/app-release.aab`
- [ ] **リリースノート**: `play-store/release_notes_0.9.0.txt`
- [ ] 署名キー（upload key / app signing）設定済み
- [ ] 内部テスト → クローズドテスト → 本番 の段階リリース

## ビルドコマンド

```bat
.\gradlew.bat testDebugUnitTest testReleaseUnitTest assembleDebug assembleRelease bundleRelease
```

## 素材ファイル一覧

```
play-store/
  icon_512.png
  feature_graphic_1024x500.png
  short_description.txt
  full_description.txt
  release_notes_0.9.0.txt
  screenshot_plan.md
  store_listing_checklist.md
  source/
    resimemo_icon.svg
    feature_graphic.svg
  scripts/
    generate_assets.py
```
