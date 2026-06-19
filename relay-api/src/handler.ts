import { isAuthorized, unauthorizedResponse } from "./auth";
import { parseReceiptWithGemini } from "./gemini";
import type { Env, ParseReceiptRequest, ParseReceiptResponse } from "./types";

const JSON_HEADERS = {
  "Content-Type": "application/json; charset=utf-8",
  "Cache-Control": "no-store",
};

export interface HandlerDeps {
  parseReceipt: (env: Env, request: ParseReceiptRequest) => Promise<ParseReceiptResponse>;
}

export const defaultHandlerDeps: HandlerDeps = {
  parseReceipt: parseReceiptWithGemini,
};

function jsonResponse(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: JSON_HEADERS,
  });
}

function errorResponse(message: string, status: number): Response {
  return jsonResponse({ error: message }, status);
}

export function validateRequest(body: unknown): ParseReceiptRequest {
  if (!body || typeof body !== "object") {
    throw new Error("Request body must be a JSON object");
  }
  const obj = body as Record<string, unknown>;
  const ocrText = String(obj.ocrText ?? "").trim();
  if (!ocrText) {
    throw new Error("ocrText is required");
  }
  if (ocrText.length > 100_000) {
    throw new Error("ocrText is too long");
  }
  return {
    ocrText,
    localCandidate: (obj.localCandidate as ParseReceiptRequest["localCandidate"]) ?? null,
    categoryPaths: Array.isArray(obj.categoryPaths)
      ? obj.categoryPaths.map(String)
      : [],
    appVersion: obj.appVersion ? String(obj.appVersion) : undefined,
    locale: obj.locale ? String(obj.locale) : "ja-JP",
  };
}

export async function handleRequest(
  request: Request,
  env: Env,
  deps: HandlerDeps = defaultHandlerDeps
): Promise<Response> {
  const url = new URL(request.url);
  const path = url.pathname.replace(/\/+$/, "") || "/";

  if (request.method === "GET" && (path === "/" || path === "/health")) {
    return jsonResponse({
      ok: true,
      service: "resimemo-ai-relay",
      endpoints: ["POST /parseReceipt"],
    });
  }

  if (path !== "/parseReceipt") {
    return errorResponse("Not Found", 404);
  }

  if (request.method !== "POST") {
    return errorResponse("Method Not Allowed", 405);
  }

  if (!isAuthorized(request, env.RELAY_AUTH_TOKEN)) {
    return unauthorizedResponse();
  }

  try {
    const body = await request.json();
    const parseRequest = validateRequest(body);
    const result = await deps.parseReceipt(env, parseRequest);
    return jsonResponse(result);
  } catch (error) {
    const message =
      error instanceof Error ? error.message : "Internal Server Error";
    const status = message.includes("required") || message.includes("must be")
      ? 400
      : 502;
    console.error("parseReceipt failed:", message);
    return errorResponse(message, status);
  }
}
