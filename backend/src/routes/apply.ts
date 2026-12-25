import { Hono } from "hono";
import type { Env } from "../env";
import { createAIProvider } from "../ai/provider";
import { ApplyEvaluateRequestSchema } from "../types";

export const applyRoute = new Hono<{ Bindings: Env }>();

applyRoute.post("/evaluate", async (c) => {
  const body = await c.req.json().catch(() => null);
  const parsed = ApplyEvaluateRequestSchema.safeParse(body);
  if (!parsed.success) {
    return c.json(
      {
        error: "bad_request",
        message: "Invalid apply evaluate payload.",
        details: parsed.error.flatten(),
      },
      400,
    );
  }

  const ai = createAIProvider(c.env, "apply");
  const feedback = await ai.evaluateApply(parsed.data);
  return c.json(feedback);
});
