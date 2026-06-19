import { buildSystemInstruction, buildUserPrompt } from "./prompt";
import type { Env, ParseReceiptRequest, ParseReceiptResponse } from "./types";
import { extractJsonObject, normalizeResponse } from "./normalize";

const DEFAULT_MODEL = "gemini-2.5-flash";

interface GeminiResponse {
  candidates?: Array<{
    content?: {
      parts?: Array<{ text?: string }>;
    };
    finishReason?: string;
  }>;
  error?: { message?: string; code?: number };
}

export async function parseReceiptWithGemini(
  env: Env,
  request: ParseReceiptRequest
): Promise<ParseReceiptResponse> {
  const apiKey = env.GEMINI_API_KEY?.trim();
  if (!apiKey) {
    throw new Error("GEMINI_API_KEY is not configured");
  }

  const model = env.GEMINI_MODEL?.trim() || DEFAULT_MODEL;
  const url = `https://generativelanguage.googleapis.com/v1beta/models/${encodeURIComponent(model)}:generateContent?key=${encodeURIComponent(apiKey)}`;

  const body = {
    systemInstruction: {
      parts: [{ text: buildSystemInstruction() }],
    },
    contents: [
      {
        role: "user",
        parts: [{ text: buildUserPrompt(request) }],
      },
    ],
    generationConfig: {
      temperature: 0.1,
      responseMimeType: "application/json",
    },
  };

  const response = await fetch(url, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(body),
  });

  const payload = (await response.json()) as GeminiResponse;

  if (!response.ok) {
    const message =
      payload.error?.message ??
      `Gemini API error HTTP ${response.status}`;
    throw new Error(message);
  }

  const text =
    payload.candidates?.[0]?.content?.parts
      ?.map((part) => part.text ?? "")
      .join("")
      .trim() ?? "";

  if (!text) {
    throw new Error("Gemini returned empty content");
  }

  const rawJson = extractJsonObject(text);
  return normalizeResponse(rawJson);
}
