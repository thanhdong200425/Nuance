import type { MiddlewareHandler } from "hono";
import type { Env } from "../env";

function timingSafeEqual(a: string, b: string): boolean {
  const encoder = new TextEncoder();
  const bufA = encoder.encode(a);
  const bufB = encoder.encode(b);
  if (bufA.byteLength !== bufB.byteLength) {
    return false;
  }
  let diff = 0;
  for (let i = 0; i < bufA.byteLength; i++) {
    diff |= bufA[i] ^ bufB[i];
  }
  return diff === 0;
}

export const bearerAuth: MiddlewareHandler<{ Bindings: Env }> = async (c, next) => {
  const expected = c.env.PERSONAL_API_TOKEN;
  if (!expected) {
    return c.json(
      { error: "server_misconfigured", message: "PERSONAL_API_TOKEN is not configured." },
      500,
    );
  }

  const header = c.req.header("Authorization") ?? "";
  if (!header.startsWith("Bearer ")) {
    return c.json({ error: "unauthorized", message: "Missing Bearer token." }, 401);
  }

  const provided = header.slice("Bearer ".length).trim();
  if (!provided || !timingSafeEqual(provided, expected)) {
    return c.json({ error: "unauthorized", message: "Invalid Bearer token." }, 401);
  }

  await next();
};
