export type AIProviderName = "gemini" | "claude";
export type TTSProviderName = "elevenlabs" | "google_cloud";

export interface Env {
  DB: D1Database;
  AUDIO_BUCKET: R2Bucket;

  // Vars (wrangler.toml)
  AI_PROVIDER: AIProviderName;
  APPLY_AI_PROVIDER: AIProviderName;
  CLAUDE_MODEL: string;
  GEMINI_MODEL: string;
  TTS_PROVIDER: TTSProviderName;
  ELEVENLABS_MODEL: string;
  ELEVENLABS_OUTPUT_FORMAT: string;
  ELEVENLABS_VOICE_US: string;
  ELEVENLABS_VOICE_UK: string;
  TTS_VOICE_US?: string;
  TTS_VOICE_UK?: string;

  // Secrets (.dev.vars / wrangler secret put)
  PERSONAL_API_TOKEN: string;
  ANTHROPIC_API_KEY?: string;
  ELEVENLABS_API_KEY?: string;
  GEMINI_API_KEY?: string;
  GOOGLE_TTS_API_KEY?: string;
}
