/** ResiMemo Android app: AiReceiptParseRequest */
export interface LocalReceiptCandidateItem {
  name: string;
  amount?: number | null;
  quantity?: number | null;
}

export interface LocalReceiptCandidate {
  storeName?: string | null;
  purchasedAt?: string | null;
  subtotalAmount?: number | null;
  taxAmount?: number | null;
  totalAmount?: number | null;
  items?: LocalReceiptCandidateItem[];
}

export interface ParseReceiptRequest {
  ocrText: string;
  localCandidate?: LocalReceiptCandidate | null;
  categoryPaths?: string[];
  appVersion?: string;
  locale?: string;
}

/** ResiMemo Android app: AiReceiptParseResponse */
export interface ReceiptItem {
  name: string;
  amount: number;
  quantity?: number | null;
  unitPrice?: number | null;
  categoryPath?: string | null;
  confidence?: "HIGH" | "MEDIUM" | "LOW" | null;
}

export interface ParseReceiptResponse {
  storeName: string | null;
  purchasedAt: string | null;
  subtotalAmount: number | null;
  taxAmount: number | null;
  totalAmount: number | null;
  paymentAmount: number | null;
  items: ReceiptItem[];
  confidence: "HIGH" | "MEDIUM" | "LOW";
  warnings: string[];
}

export interface Env {
  GEMINI_API_KEY: string;
  GEMINI_MODEL?: string;
  RELAY_AUTH_TOKEN: string;
}
