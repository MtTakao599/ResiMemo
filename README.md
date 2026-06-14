# ResiMemo

Android 向けローカル家計簿アプリ。レシート OCR と手入力で支出を記録します。

## 基本方針

- **一般公開版はローカル解析が基本**です（ML Kit OCR + アプリ内パーサー）
- データは端末内に保存（完全ローカル動作）
- 広告なし

## AI解析（β・開発者向け）

AI解析は **一般公開向け機能ではなく**、開発者・検証用の β 機能です。

| 項目 | 内容 |
|------|------|
| 目的 | 開発者自身の検証・改善 |
| 一般ユーザー | release ビルドでは **設定も実行も非表示・無効** |
| API キー | **Android アプリに Gemini API キーは保存しない** |
| 中継 API | [`relay-api/`](relay-api/)（Cloudflare Workers + Gemini）を **自分用・検証用** にデプロイ |
| 運用方針 | **一般ユーザーに開発者の Gemini キーを使わせる運用は当面しない** |

### ビルドフラグ

`BuildConfig.ENABLE_AI_PARSE_SETTINGS`

| ビルド | 値 | 動作 |
|--------|-----|------|
| debug | `true` | 設定画面に AI 解析項目を表示。実行可能 |
| release | `false` | AI 設定 UI 非表示。設定値が残っていても AI 実行しない |

### 開発者向けセットアップ

1. [`relay-api/README.md`](relay-api/README.md) に従い Cloudflare Workers をデプロイ
2. debug ビルドの **設定 → AI解析（β・開発者向け）** で以下を入力:
   - AI解析エンドポイント: `https://xxxx.workers.dev/parseReceipt`
   - AI解析トークン: `RELAY_AUTH_TOKEN` に設定した値

## プロジェクト構成

```
app/           Android アプリ本体
relay-api/     AI 解析中継 API（開発者向け・任意）
```

## ビルド

```bash
./gradlew assembleDebug    # AI 設定あり（開発者向け）
./gradlew assembleRelease  # AI 設定なし（一般公開向け）
```

## テスト

```bash
./gradlew testDebugUnitTest
cd relay-api && npm test
```
