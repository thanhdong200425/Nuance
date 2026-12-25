import { Hono } from "hono";
import type { Env } from "../env";
import { synthesizeOrGetCachedTts } from "../tts/provider";
import { TtsRequestSchema } from "../types";

export const ttsRoute = new Hono<{ Bindings: Env }>();
export const audioRoute = new Hono<{ Bindings: Env }>();

ttsRoute.post("/", async (c) => {
  const body = await c.req.json().catch(() => null);
  const parsed = TtsRequestSchema.safeParse(body);
  if (!parsed.success) {
    return c.json(
      {
        error: "bad_request",
        message: "Invalid TTS payload.",
        details: parsed.error.flatten(),
      },
      400,
    );
  }

  const result = await synthesizeOrGetCachedTts(c.env, parsed.data.text, parsed.data.accent);
  const encodedKey = encodeURIComponent(result.audioKey);
  return c.json({
    audioKey: result.audioKey,
    audioUrl: `/v1/audio/${encodedKey}`,
    cached: result.cached,
    contentType: result.contentType,
  });
});

audioRoute.get("/:key", async (c) => {
  const key = decodeURIComponent(c.req.param("key"));
  const object = await c.env.AUDIO_BUCKET.get(key);
  if (!object) {
    return c.json({ error: "not_found", message: "Audio file not found." }, 404);
  }

  const headers = new Headers();
  headers.set("Content-Type", object.httpMetadata?.contentType ?? "audio/mpeg");
  headers.set("Cache-Control", "public, max-age=31536000, immutable");
  return new Response(object.body, { status: 200, headers });
});
