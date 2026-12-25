import type { Env } from "../env";

export type Accent = "us" | "uk";

export interface TtsResult {
  audioKey: string;
  cached: boolean;
  contentType: string;
}

async function sha256Hex(input: string): Promise<string> {
  const data = new TextEncoder().encode(input);
  const digest = await crypto.subtle.digest("SHA-256", data);
  return Array.from(new Uint8Array(digest))
    .map((byte) => byte.toString(16).padStart(2, "0"))
    .join("");
}

function decodeBase64ToBytes(base64: string): Uint8Array {
  const binary = atob(base64);
  const bytes = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i++) {
    bytes[i] = binary.charCodeAt(i);
  }
  return bytes;
}

export async function synthesizeOrGetCachedTts(
  env: Env,
  text: string,
  accent: Accent,
): Promise<TtsResult> {
  const normalizedText = text.trim();
  const voiceName =
    accent === "uk"
      ? env.TTS_VOICE_UK || "en-GB-Chirp3-HD-Achernar"
      : env.TTS_VOICE_US || "en-US-Chirp3-HD-Achernar";
  const languageCode = accent === "uk" ? "en-GB" : "en-US";

  const hash = await sha256Hex(`${voiceName}|${normalizedText.toLowerCase()}`);
  const audioKey = `tts/${accent}/${hash}.mp3`;
  const contentType = "audio/mpeg";

  const existing = await env.AUDIO_BUCKET.head(audioKey);
  if (existing) {
    return { audioKey, cached: true, contentType };
  }

  if (!env.GOOGLE_TTS_API_KEY) {
    throw new Error("GOOGLE_TTS_API_KEY is not configured.");
  }

  const endpoint = `https://texttospeech.googleapis.com/v1/text:synthesize?key=${encodeURIComponent(env.GOOGLE_TTS_API_KEY)}`;
  const response = await fetch(endpoint, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({
      input: { text: normalizedText },
      voice: { languageCode, name: voiceName },
      audioConfig: { audioEncoding: "MP3", speakingRate: 0.96 },
    }),
  });

  if (!response.ok) {
    const errorText = await response.text();
    throw new Error(`Google Cloud TTS error (${response.status}): ${errorText}`);
  }

  const data = (await response.json()) as { audioContent?: string };
  if (!data.audioContent) {
    throw new Error("Google Cloud TTS returned empty audioContent.");
  }

  const audioBytes = decodeBase64ToBytes(data.audioContent);
  await env.AUDIO_BUCKET.put(audioKey, audioBytes, {
    httpMetadata: {
      contentType,
      cacheControl: "public, max-age=31536000, immutable",
    },
  });

  await env.DB.prepare(
    `INSERT OR IGNORE INTO tts_cache (audio_key, text, accent, voice_name, content_type, byte_size, created_at)
     VALUES (?, ?, ?, ?, ?, ?, ?)`,
  )
    .bind(
      audioKey,
      normalizedText,
      accent,
      voiceName,
      contentType,
      audioBytes.byteLength,
      new Date().toISOString(),
    )
    .run();

  return { audioKey, cached: false, contentType };
}
