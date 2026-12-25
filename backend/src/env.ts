export type AIProviderName = "gemini" | "claude";

export interface Env {
  DB: D1Database;
  AUDIO_BUCKET: R2Bucket;

  // Vars (wrangler.toml)
  AI_PROVIDER: AIProviderName;
  APPLY_AI_PROVIDER: AIProviderName;
  GEMINI_MODEL: string;
  CLAUDE_MODEL: string;
  TTS_PROVIDER: string;
  TTS_VOICE_US: string;
  TTS_VOICE_UK: string;

  // Secrets (.dev.vars / wrangler secret put)
  PERSONAL_API_TOKEN: string;
  GEMINI_API_KEY?: string;
  ANTHROPIC_API_KEY?: string;
  GOOGLE_TTS_API_KEY?: string;
}
