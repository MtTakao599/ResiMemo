import { describe, expect, it, vi } from "vitest";
import { AUTH_HEADER } from "./auth";
import { handleRequest } from "./handler";
import type { Env, ParseReceiptResponse } from "./types";

const mockResponse: ParseReceiptResponse = {
  storeName: "テスト店",
  purchasedAt: "2026-06-14",
  subtotalAmount: 100,
  taxAmount: 10,
  totalAmount: 110,
  paymentAmount: 110,
  items: [{ name: "商品", amount: 100 }],
  confidence: "HIGH",
  warnings: [],
};

const env: Env = {
  GEMINI_API_KEY: "gemini-key",
  RELAY_AUTH_TOKEN: "relay-secret",
};

function postParseReceipt(token?: string, body: unknown = { ocrText: "test receipt" }) {
  const headers: Record<string, string> = {
    "Content-Type": "application/json",
  };
  if (token !== undefined) {
    headers[AUTH_HEADER] = token;
  }
  return new Request("https://example.com/parseReceipt", {
    method: "POST",
    headers,
    body: JSON.stringify(body),
  });
}

describe("handleRequest auth", () => {
  it("returns 200 with valid token and calls Gemini handler", async () => {
    const parseReceipt = vi.fn(async () => mockResponse);
    const response = await handleRequest(
      postParseReceipt("relay-secret"),
      env,
      { parseReceipt }
    );
    expect(response.status).toBe(200);
    expect(parseReceipt).toHaveBeenCalledOnce();
    const body = await response.json();
    expect(body.storeName).toBe("テスト店");
  });

  it("returns 401 without token and does not call Gemini", async () => {
    const parseReceipt = vi.fn(async () => mockResponse);
    const response = await handleRequest(
      postParseReceipt(undefined),
      env,
      { parseReceipt }
    );
    expect(response.status).toBe(401);
    expect(await response.json()).toEqual({ error: "unauthorized" });
    expect(parseReceipt).not.toHaveBeenCalled();
  });

  it("returns 401 with wrong token and does not call Gemini", async () => {
    const parseReceipt = vi.fn(async () => mockResponse);
    const response = await handleRequest(
      postParseReceipt("wrong-token"),
      env,
      { parseReceipt }
    );
    expect(response.status).toBe(401);
    expect(await response.json()).toEqual({ error: "unauthorized" });
    expect(parseReceipt).not.toHaveBeenCalled();
  });

  it("returns 200 for GET /health without auth and does not call Gemini", async () => {
    const parseReceipt = vi.fn(async () => mockResponse);
    const response = await handleRequest(
      new Request("https://example.com/health", { method: "GET" }),
      env,
      { parseReceipt }
    );
    expect(response.status).toBe(200);
    expect(parseReceipt).not.toHaveBeenCalled();
  });
});
