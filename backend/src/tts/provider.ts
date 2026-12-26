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

const DEFAULT_ELEVENLABS_MODEL = "eleven_flash_v2_5";
const DEFAULT_ELEVENLABS_OUTPUT_FORMAT = "mp3_44100_128";
// ElevenLabs Infinity voices (permanent; legacy Default voices retire Dec 31, 2026)
const DEFAULT_ELEVENLABS_VOICE_US = "WQP7cQUF5aAS6Axh5yaa"; // Elara - Crisp Pro Narrator
const DEFAULT_ELEVENLABS_VOICE_UK = "6WwXjDDEMyNmFG95zycZ"; // Eldrin - Crisp British Baritone
const DEFAULT_GOOGLE_VOICE_US = "en-US-Chirp3-HD-Achernar";
const DEFAULT_GOOGLE_VOICE_UK = "en-GB-Chirp3-HD-Achernar";

async function synthesizeWithElevenLabs(
  env: Env,
  text: string,
  voiceId: string,
  modelId: string,
  outputFormat: string,
): Promise<Uint8Array> {
  if (!env.ELEVENLABS_API_KEY) {
    throw new Error("ELEVENLABS_API_KEY is not configured.");
  }

  const endpoint = `https://api.elevenlabs.io/v1/text-to-speech/${encodeURIComponent(voiceId)}?output_format=${encodeURIComponent(outputFormat)}`;
  const voiceSettings: { stability: number; similarity_boost: number; speed?: number } = {
    stability: 0.55,
    similarity_boost: 0.75,
  };
  // Eleven v4 does not apply voice_settings.speed; Flash v2.5 and Multilingual v2 do.
  if (!modelId.startsWith("eleven_v4")) {
    voiceSettings.speed = 0.96;
  }

  const response = await fetch(endpoint, {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
      Accept: "audio/mpeg",
      "xi-api-key": env.ELEVENLABS_API_KEY,
    },
    body: JSON.stringify({
      text,
      model_id: modelId,
      voice_settings: voiceSettings,
    }),
  });

  if (!response.ok) {
    const errorText = await response.text();
    throw new Error(`ElevenLabs TTS error (${response.status}): ${errorText}`);
  }

  const audioBytes = new Uint8Array(await response.arrayBuffer());
  if (audioBytes.byteLength === 0) {
    throw new Error("ElevenLabs TTS returned empty audio.");
  }
  return audioBytes;
}

async function synthesizeWithGoogleCloud(
  env: Env,
  text: string,
  accent: Accent,
  voiceName: string,
): Promise<Uint8Array> {
  if (!env.GOOGLE_TTS_API_KEY) {
    throw new Error("GOOGLE_TTS_API_KEY is not configured.");
  }

  const languageCode = accent === "uk" ? "en-GB" : "en-US";
  const endpoint = `https://texttospeech.googleapis.com/v1/text:synthesize?key=${encodeURIComponent(env.GOOGLE_TTS_API_KEY)}`;
  const response = await fetch(endpoint, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({
      input: { text },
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

  return decodeBase64ToBytes(data.audioContent);
}

export async function synthesizeOrGetCachedTts(
  env: Env,
  text: string,
  accent: Accent,
): Promise<TtsResult> {
  const normalizedText = text.trim();
  const provider = env.TTS_PROVIDER || "elevenlabs";

  let voiceName: string;
  let cacheSeed: string;
  let synthesize: () => Promise<Uint8Array>;

  if (provider === "google_cloud") {
    voiceName =
      accent === "uk"
        ? env.TTS_VOICE_UK || DEFAULT_GOOGLE_VOICE_UK
        : env.TTS_VOICE_US || DEFAULT_GOOGLE_VOICE_US;
    cacheSeed = `${voiceName}|${normalizedText.toLowerCase()}`;
    synthesize = () => synthesizeWithGoogleCloud(env, normalizedText, accent, voiceName);
  } else {
    const modelId = env.ELEVENLABS_MODEL || DEFAULT_ELEVENLABS_MODEL;
    const outputFormat = env.ELEVENLABS_OUTPUT_FORMAT || DEFAULT_ELEVENLABS_OUTPUT_FORMAT;
    const voiceId =
      accent === "uk"
        ? env.ELEVENLABS_VOICE_UK || DEFAULT_ELEVENLABS_VOICE_UK
        : env.ELEVENLABS_VOICE_US || DEFAULT_ELEVENLABS_VOICE_US;
    voiceName = `elevenlabs:${modelId}:${voiceId}`;
    cacheSeed = `elevenlabs|${modelId}|${outputFormat}|${voiceId}|${normalizedText.toLowerCase()}`;
    synthesize = () =>
      synthesizeWithElevenLabs(env, normalizedText, voiceId, modelId, outputFormat);
  }

  const hash = await sha256Hex(cacheSeed);
  const audioKey = `tts/${accent}/${hash}.mp3`;
  const contentType = "audio/mpeg";

  const existing = await env.AUDIO_BUCKET.head(audioKey);
  if (existing) {
    return { audioKey, cached: true, contentType };
  }

  const audioBytes = await synthesize();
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
