export const AUTH_HEADER = "X-ResiMemo-Token";

export function isAuthorized(
  request: Request,
  expectedToken: string | undefined
): boolean {
  const configured = expectedToken?.trim();
  if (!configured) return false;
  const provided = request.headers.get(AUTH_HEADER)?.trim();
  return provided === configured;
}

export function unauthorizedResponse(): Response {
  return new Response(JSON.stringify({ error: "unauthorized" }), {
    status: 401,
    headers: {
      "Content-Type": "application/json; charset=utf-8",
      "Cache-Control": "no-store",
    },
  });
}
