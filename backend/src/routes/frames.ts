import { Hono } from "hono";
import type { Env } from "../env";
import { createAIProvider } from "../ai/provider";
import { FrameExtractRequestSchema, FrameExtractResponseSchema } from "../types";

export const framesRoute = new Hono<{ Bindings: Env }>();

function ensureWritingTag(tags: string[]): string[] {
  const cleaned = Array.from(
    new Set(
      tags
        .map((tag) => tag.trim().replace(/^#+/, ""))
        .filter((tag) => tag.length > 0),
    ),
  );
  if (!cleaned.some((tag) => tag.toLowerCase() === "writing")) {
    cleaned.unshift("Writing");
  }
  return cleaned;
}

framesRoute.post("/extract", async (c) => {
  const body = await c.req.json().catch(() => null);
  const parsed = FrameExtractRequestSchema.safeParse(body);
  if (!parsed.success) {
    return c.json(
      {
        error: "bad_request",
        message: "Invalid frame extract payload.",
        details: parsed.error.flatten(),
      },
      400,
    );
  }

  const ai = createAIProvider(c.env, "lookup");
  const raw = await ai.extractFrames(parsed.data);

  const normalizedFrames = raw.frames.map((item) => {
    const cloze = item.clozePrompt.trim();
    return {
      ...item,
      registerLevel: item.registerLevel ?? 5,
      clozePrompt: cloze.includes("______")
        ? cloze
        : cloze.replace(/_{3,}/g, "______") || item.exampleEn,
      suggestedTags: ensureWritingTag(item.suggestedTags),
    };
  });

  const response = FrameExtractResponseSchema.parse({ frames: normalizedFrames });
  return c.json(response);
});
