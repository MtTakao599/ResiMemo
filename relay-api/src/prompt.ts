import type { ParseReceiptRequest } from "./types";

const RESPONSE_SCHEMA = `{
  "storeName": string | null,
  "purchasedAt": string | null,
  "subtotalAmount": number | null,
  "taxAmount": number | null,
  "totalAmount": number | null,
  "paymentAmount": number | null,
  "items": [
    {
      "name": string,
      "amount": number,
      "quantity": number | null,
      "unitPrice": number | null,
      "categoryPath": string | null,
      "confidence": "HIGH" | "MEDIUM" | "LOW" | null
    }
  ],
  "confidence": "HIGH" | "MEDIUM" | "LOW",
  "warnings": string[]
}`;

export function buildSystemInstruction(): string {
  return `あなたは日本のレシートを家計簿用JSONに変換するパーサーです。

ルール:
- 入力は ML Kit OCR で読み取ったレシート全文（日本語テキスト）です。画像はありません。
- 店舗名、購入日時、明細、税額、合計を抽出する。
- 明細に含めない: 広告文、住所、電話番号、登録番号、ポイント、クレジット控え、支払い控え、レシート番号のみの行。
- 金額の整合を最優先: 明細合計 + 税額 ≈ 合計（税込レシートでは明細が税込のことが多い）。
- 税込/税抜の整合を確認する。不明なら warnings に記載し confidence を下げる。
- categoryPath は与えられた categoryPaths から最も近いものを選ぶ。不明なら null。
- 推測しすぎない。迷う場合は confidence を LOW にする。
- 出力は JSON のみ。Markdown、説明文、コードフェンスは禁止。

出力スキーマ:
${RESPONSE_SCHEMA}`;
}

export function buildUserPrompt(request: ParseReceiptRequest): string {
  const categoryPaths = request.categoryPaths?.length
    ? request.categoryPaths.join("\n")
    : "(なし)";

  const localCandidateJson = request.localCandidate
    ? JSON.stringify(request.localCandidate, null, 2)
    : "null";

  return `locale: ${request.locale ?? "ja-JP"}
appVersion: ${request.appVersion ?? "unknown"}

利用可能な categoryPaths:
${categoryPaths}

localCandidate（参考。必ずしも正しくない）:
${localCandidateJson}

ocrText:
"""
${request.ocrText}
"""

上記 ocrText からレシート情報を抽出し、指定スキーマの JSON オブジェクト1つだけを返してください。`;
}
