# 開発中のデータ保護

レシメモの家計簿データは端末内の Room DB（`resimemo.db`）と `filesDir/receipt_images/` に保存されます。

## 再ビルド・インストール時の挙動

| 操作 | データ |
|---|---|
| Android Studio / Cursor から Run（上書きインストール） | 通常は残る |
| `./gradlew installDebug` | 通常は残る |
| `adb install -r app-debug.apk` | 通常は残る |
| `adb uninstall` → 再インストール | **消える** |

## 開発中にデータを失いにくくする手順

1. アンインストール前に **画像込みバックアップ** を作成する
2. 再インストール後に **画像込みバックアップから復元** する
3. 通常の Run / 上書きインストールではデータは残る想定
4. `adb uninstall` を実行するとデータは消える（Android の仕様）

## DB migration 方針

- **release**: `fallbackToDestructiveMigration()` は使わない（サイレント消去を防ぐ）
- **debug**: schema 不一致時のみ destructive migration を許可（開発利便性）
- schema 変更時は `ResiMemoDatabaseMigrations` に `Migration` を追加する

## applicationId

- debug / release とも `com.mttakao.resimemo`（suffix なし）
- 別アプリ扱いにならないよう、debug 専用の `applicationIdSuffix` は付けていない

## 自動バックアップ（Android Auto Backup）

- PIN・AI トークン等の機密設定はクラウドバックアップから除外
- レシート画像の自動バックアップは慎重に扱い、手動の画像込み ZIP を優先
