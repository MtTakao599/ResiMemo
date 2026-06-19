# ResiMemo AI 解析中継 API（Cloudflare Workers + Gemini）

ResiMemo Android アプリから OCR 全文を受け取り、Gemini API で構造化 JSON を返す **開発者向け・検証用** の中継 API です。

> **重要:** この API は自分用・検証用です。一般公開版 ResiMemo（release ビルド）では AI 解析は無効化され、一般ユーザーに開発者の Gemini キーを使わせる運用は想定していません。

- **エンドポイント:** `POST /parseReceipt`
- **認証:** `X-ResiMemo-Token` ヘッダー（Secret `RELAY_AUTH_TOKEN`）
- **Gemini キー:** Worker Secret `GEMINI_API_KEY`（**Android アプリには保存しない**）

## 前提

- [Node.js](https://nodejs.org/) 18+
- [Cloudflare アカウント](https://dash.cloudflare.com/)
- [Google AI Studio](https://aistudio.google.com/) で取得した Gemini API キー

## 1. セットアップ

```bash
cd relay-api
npm install
```

## 2. ローカル開発

`.dev.vars` にキーを置きます（git 管理外）:

```bash
# relay-api/.dev.vars
GEMINI_API_KEY=your-gemini-api-key-here
RELAY_AUTH_TOKEN=your-shared-relay-token-here
# ローカルだけ別モデルを試す場合（任意。未指定時は wrangler.toml の GEMINI_MODEL を使用）
# GEMINI_MODEL=gemini-2.5-flash-lite
```

起動:

```bash
npm run dev
```

疎通確認:

```bash
curl -s -X POST http://127.0.0.1:8787/parseReceipt \
  -H "Content-Type: application/json" \
  -H "X-ResiMemo-Token: your-shared-relay-token-here" \
  -d @sample-request.json
```

## 3. Cloudflare へデプロイ

```bash
npx wrangler login
npx wrangler secret put GEMINI_API_KEY
npx wrangler secret put RELAY_AUTH_TOKEN
npm run deploy
```

成功すると URL が表示されます。例:

```
https://resimemo-ai-relay.<your-subdomain>.workers.dev
```

本番疎通:

```bash
curl -s -X POST "https://resimemo-ai-relay.<your-subdomain>.workers.dev/parseReceipt" \
  -H "Content-Type: application/json" \
  -H "X-ResiMemo-Token: your-shared-relay-token-here" \
  -d @sample-request.json
```

## 4. ResiMemo アプリ側の設定（debug ビルドのみ）

release ビルドでは AI 解析設定は表示されません。debug ビルドで **設定 → AI解析（β・開発者向け）**:

| 項目 | 値 |
|------|-----|
| **AI解析エンドポイント** | `https://resimemo-ai-relay.<your-subdomain>.workers.dev/parseReceipt` |
| **AI解析トークン** | `RELAY_AUTH_TOKEN` に設定した値 |

- AI解析モード: 「必要時のみ使う」または「常に使う」
- タイムアウト: 15 秒程度

## 認証

`POST /parseReceipt` では以下ヘッダーが **必須** です。

```
X-ResiMemo-Token: <RELAY_AUTH_TOKEN と同じ値>
```

認証失敗時（ヘッダーなし / 不一致）:

```json
HTTP 401
{ "error": "unauthorized" }
```

Gemini API は呼び出されません。

`GET /health` は認証不要です（Gemini も呼びません）。

## API 仕様

### POST /parseReceipt

**Request** (`AiReceiptParseRequest`)

```json
{
  "ocrText": "OCR全文...",
  "localCandidate": { "storeName": "店名", "items": [] },
  "categoryPaths": ["食費 > 食材 > 野菜"],
  "appVersion": "0.5.0",
  "locale": "ja-JP"
}
```

**Response** (`AiReceiptParseResponse`)

```json
{
  "storeName": "ローソン 横浜新山下三丁目店",
  "purchasedAt": "2026-06-14 03:21",
  "subtotalAmount": 957,
  "taxAmount": 70,
  "totalAmount": 957,
  "paymentAmount": 957,
  "items": [{ "name": "ピザロール ハム＆チーズ", "amount": 270 }],
  "confidence": "MEDIUM",
  "warnings": []
}
```

### GET /health

```json
{ "ok": true, "service": "resimemo-ai-relay", "endpoints": ["POST /parseReceipt"] }
```

## 環境変数

| 名前 | 種別 | 説明 |
|------|------|------|
| `GEMINI_API_KEY` | **Secret（必須）** | Google Gemini API キー |
| `RELAY_AUTH_TOKEN` | **Secret（必須）** | アプリ共有トークン |
| `GEMINI_MODEL` | var（任意） | モデル名。**`wrangler.toml` の `[vars]` で変更**（既定: `gemini-2.5-flash`）。変更後は再デプロイが必要 |

### GEMINI_MODEL の変更

`relay-api/wrangler.toml` の `GEMINI_MODEL` を編集し、再デプロイします。

```toml
[vars]
GEMINI_MODEL = "gemini-2.5-flash"   # 例: gemini-2.5-flash-lite など
```

```bash
npm run deploy
```

利用可能なモデルと無料枠の上限は **Google AI Studio → API keys → Rate limits** でプロジェクトごとに確認してください。モデルによっては無料枠が `limit: 0` になることがあります（例: 一部プロジェクトでの `gemini-2.0-flash`）。

## セキュリティ・運用方針

- AI解析は ResiMemo の **開発者向け β 機能**（release では無効化）
- Gemini API キーは Worker Secret のみ。Android アプリには保存しない
- relay-api は **自分用・検証用**。一般ユーザーに開発者の Gemini キーを使わせない
- 共有トークン（`RELAY_AUTH_TOKEN`）で Worker への不正利用を抑止

## テスト

```bash
npm test
```

## トラブルシューティング

| 症状 | 対処 |
|------|------|
| HTTP 401 | トークン不一致。`RELAY_AUTH_TOKEN` とアプリ設定を確認 |
| `GEMINI_API_KEY is not configured` | `wrangler secret put GEMINI_API_KEY` |
| アプリ「AI解析トークン未設定」 | 設定画面で AI解析トークンを入力 |
| HTTP 502 / Gemini error | AI Studio でキー・課金を確認 |
| **Quota exceeded**（`generate_content_free_tier_requests`, `limit: 0`） | 下記「Quota exceeded」を参照 |

### Quota exceeded（無料枠超過・limit: 0）

Worker や Gemini から次のようなエラーが返る場合:

```
Quota exceeded for metric: generate_content_free_tier_requests, limit: 0
model: gemini-2.0-flash
```

**確認すること:**

1. **Gemini API の billing / rate limit**  
   [Google AI Studio](https://aistudio.google.com/) → 対象プロジェクト → **API keys** → **Rate limits** で、モデルごとの RPM / RPD と無料枠の有無を確認する。

2. **モデルの無料枠が 0 の場合**  
   - **課金（Billing）を有効化**して Paid tier を使う、または  
   - **`GEMINI_MODEL` を無料枠のある別モデルに変更**する（例: `gemini-2.5-flash`, `gemini-2.5-flash-lite`）

3. **`GEMINI_MODEL` は `wrangler.toml` で変更可能**  
   `relay-api/wrangler.toml` の `[vars].GEMINI_MODEL` を編集し、`npm run deploy` で再デプロイする。ローカル開発では `.dev.vars` に `GEMINI_MODEL=...` を追加して上書きすることもできる。

## ファイル構成

```
relay-api/
  src/
    index.ts       # Worker エントリ
    handler.ts     # ルーティング・認証
    auth.ts        # トークン検証
    gemini.ts      # Gemini API 呼び出し
    prompt.ts      # プロンプト
    normalize.ts   # レスポンス正規化
    handler.test.ts
  wrangler.toml
  sample-request.json
  README.md
```
