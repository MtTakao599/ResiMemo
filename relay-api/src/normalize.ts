import type { ParseReceiptResponse, ReceiptItem } from "./types";

const AMOUNT_TOLERANCE = 5;
const MAX_ITEMS = 200;
const MAX_REASONABLE_TOTAL = 10_000_000;

type Confidence = "HIGH" | "MEDIUM" | "LOW";

function toConfidence(value: unknown): Confidence {
  const s = String(value ?? "LOW").toUpperCase();
  if (s === "HIGH" || s === "MEDIUM" || s === "LOW") return s;
  return "LOW";
}

function toPositiveInt(value: unknown): number | null {
  if (value == null || value === "") return null;
  const n = typeof value === "number" ? value : Number(value);
  if (!Number.isFinite(n) || n <= 0) return null;
  return Math.round(n);
}

function toNonNegativeInt(value: unknown): number | null {
  if (value == null || value === "") return null;
  const n = typeof value === "number" ? value : Number(value);
  if (!Number.isFinite(n) || n < 0) return null;
  return Math.round(n);
}

function normalizeItem(raw: unknown): ReceiptItem | null {
  if (!raw || typeof raw !== "object") return null;
  const obj = raw as Record<string, unknown>;
  const name = String(obj.name ?? "").trim();
  const amount = toPositiveInt(obj.amount);
  if (!name || amount == null) return null;

  const quantityRaw = obj.quantity;
  const quantity =
    quantityRaw == null || quantityRaw === ""
      ? null
      : Number(quantityRaw);
  const unitPrice = toPositiveInt(obj.unitPrice);
  const categoryPath =
    typeof obj.categoryPath === "string" && obj.categoryPath.trim()
      ? obj.categoryPath.trim()
      : null;
  const confidence = obj.confidence ? toConfidence(obj.confidence) : null;

  return {
    name,
    amount,
    quantity: quantity != null && Number.isFinite(quantity) && quantity > 0 ? quantity : null,
    unitPrice,
    categoryPath,
    confidence,
  };
}

/** Gemini 生出力を AiReceiptParseResponse 形に正規化し、整合性 warnings を付与 */
export function normalizeResponse(raw: unknown): ParseReceiptResponse {
  const obj =
    raw && typeof raw === "object" ? (raw as Record<string, unknown>) : {};

  const warnings: string[] = Array.isArray(obj.warnings)
    ? obj.warnings.map((w) => String(w)).filter(Boolean)
    : [];

  const items: ReceiptItem[] = Array.isArray(obj.items)
    ? obj.items
        .map(normalizeItem)
        .filter((item): item is ReceiptItem => item != null)
        .slice(0, MAX_ITEMS)
    : [];

  let confidence = toConfidence(obj.confidence);
  const totalAmount = toPositiveInt(obj.totalAmount);
  const subtotalAmount = toPositiveInt(obj.subtotalAmount);
  const taxAmount = toNonNegativeInt(obj.taxAmount);
  const paymentAmount = toPositiveInt(obj.paymentAmount);

  const storeName =
    typeof obj.storeName === "string" && obj.storeName.trim()
      ? obj.storeName.trim()
      : null;
  const purchasedAt =
    typeof obj.purchasedAt === "string" && obj.purchasedAt.trim()
      ? obj.purchasedAt.trim()
      : null;

  if (totalAmount == null) {
    warnings.push("totalAmount を抽出できませんでした");
    confidence = "LOW";
  } else if (totalAmount > MAX_REASONABLE_TOTAL) {
    warnings.push(`totalAmount が異常値です (${totalAmount})`);
    confidence = "LOW";
  }

  if (items.length === 0 && totalAmount != null) {
    warnings.push("明細0件なのに totalAmount があります");
    confidence = "LOW";
  }

  const itemsTotal = items.reduce((sum, item) => sum + item.amount, 0);

  if (subtotalAmount != null && items.length > 0) {
    const diff = Math.abs(itemsTotal - subtotalAmount);
    if (diff > AMOUNT_TOLERANCE) {
      warnings.push(
        `明細合計(${itemsTotal})と subtotal(${subtotalAmount})の差が大きい`
      );
      if (confidence === "HIGH") confidence = "MEDIUM";
    }
  }

  const tax = taxAmount ?? 0;
  if (subtotalAmount != null && totalAmount != null && taxAmount != null) {
    const expected = subtotalAmount + tax;
    if (Math.abs(expected - totalAmount) > AMOUNT_TOLERANCE) {
      warnings.push(
        `subtotal(${subtotalAmount})+tax(${tax}) と total(${totalAmount}) が一致しない`
      );
      confidence = "LOW";
    }
  } else if (items.length > 0 && totalAmount != null) {
    const diffWithTax = Math.abs(itemsTotal + tax - totalAmount);
    if (diffWithTax > AMOUNT_TOLERANCE) {
      warnings.push(
        `明細合計+税(${itemsTotal}+${tax}) と total(${totalAmount}) の差が大きい`
      );
      if (confidence === "HIGH") confidence = "MEDIUM";
    }
  }

  if (paymentAmount != null && totalAmount != null) {
    if (Math.abs(paymentAmount - totalAmount) > AMOUNT_TOLERANCE) {
      warnings.push(
        `paymentAmount(${paymentAmount}) と totalAmount(${totalAmount}) が一致しない`
      );
      if (confidence === "HIGH") confidence = "MEDIUM";
    }
  }

  return {
    storeName,
    purchasedAt,
    subtotalAmount,
    taxAmount,
    totalAmount,
    paymentAmount,
    items,
    confidence,
    warnings,
  };
}

export function extractJsonObject(text: string): unknown {
  const trimmed = text.trim();
  try {
    return JSON.parse(trimmed);
  } catch {
    const start = trimmed.indexOf("{");
    const end = trimmed.lastIndexOf("}");
    if (start >= 0 && end > start) {
      return JSON.parse(trimmed.slice(start, end + 1));
    }
    throw new Error("Gemini response is not valid JSON");
  }
}
