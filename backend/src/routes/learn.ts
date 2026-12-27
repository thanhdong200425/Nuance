import { Hono } from "hono";
import type { Env } from "../env";
import { createAIProvider } from "../ai/provider";
import { assignExerciseTypes, sanitizeLearnItems } from "../learn/planner";
import { synthesizeOrGetCachedTts } from "../tts/provider";
import { LearnSessionRequestSchema, LearnSessionResponseSchema } from "../types";

export const learnRoute = new Hono<{ Bindings: Env }>();

learnRoute.post("/session", async (c) => {
  const body = await c.req.json().catch(() => null);
  const parsed = LearnSessionRequestSchema.safeParse(body);
  if (!parsed.success) {
    return c.json(
      {
        error: "bad_request",
        message: "Invalid learn session payload.",
        details: parsed.error.flatten(),
      },
      400,
    );
  }

  const { cards, preferredAccent, audioEnabled } = parsed.data;
  const plannedCards = assignExerciseTypes(cards, audioEnabled);

  const ai = createAIProvider(c.env, "learn");
  const aiPayload = await ai.generateLearnSession(plannedCards);
  const items = sanitizeLearnItems(plannedCards, aiPayload.items);

  // Pre-warm R2-cached ElevenLabs TTS for listening exercises without failing the session if one fails.
  const listeningIndices = items
    .map((item, idx) => ({ item, idx }))
    .filter(
      ({ item }) =>
        (item.exerciseType === "listen_choice" || item.exerciseType === "listen_type") &&
        typeof item.audioText === "string" &&
        item.audioText.trim().length > 0 &&
        item.audioText.trim().length <= 300,
    );

  if (listeningIndices.length > 0) {
    const results = await Promise.allSettled(
      listeningIndices.map(({ item }) =>
        synthesizeOrGetCachedTts(c.env, item.audioText!.trim(), preferredAccent),
      ),
    );
    results.forEach((result, i) => {
      if (result.status === "fulfilled") {
        const { idx } = listeningIndices[i];
        items[idx] = {
          ...items[idx],
          audioKey: result.value.audioKey,
          audioUrl: `/v1/audio/${encodeURIComponent(result.value.audioKey)}`,
        };
      } else {
        console.warn("TTS prewarm failed for learn item:", result.reason);
      }
    });
  }

  const response = LearnSessionResponseSchema.parse({
    sessionId: crypto.randomUUID(),
    accent: preferredAccent,
    items,
    createdAt: new Date().toISOString(),
  });

  return c.json(response);
});
