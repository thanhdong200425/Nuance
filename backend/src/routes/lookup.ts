import { Hono } from "hono";
import type { Env } from "../env";
import { createAIProvider } from "../ai/provider";
import { LookupRequestSchema } from "../types";

export const lookupRoute = new Hono<{ Bindings: Env }>();

lookupRoute.post("/", async (c) => {
  const body = await c.req.json().catch(() => null);
  const parsed = LookupRequestSchema.safeParse(body);
  if (!parsed.success) {
    return c.json(
      {
        error: "bad_request",
        message: "Invalid lookup payload.",
        details: parsed.error.flatten(),
      },
      400,
    );
  }

  const ai = createAIProvider(c.env, "lookup");
  const payload = await ai.lookup(parsed.data.query);
  const id = crypto.randomUUID();
  const createdAt = new Date().toISOString();

  const responseBody = {
    id,
    query: parsed.data.query,
    ...payload,
    createdAt,
  };

  await c.env.DB.prepare(
    `INSERT INTO lookup_history (id, query, mode, response_json, created_at)
     VALUES (?, ?, ?, ?, ?)`,
  )
    .bind(id, parsed.data.query, payload.mode, JSON.stringify(responseBody), createdAt)
    .run();

  return c.json(responseBody);
});
