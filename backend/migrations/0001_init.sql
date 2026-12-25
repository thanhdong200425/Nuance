-- Nuance D1 schema (v1)

CREATE TABLE IF NOT EXISTS cards (
  id TEXT PRIMARY KEY,
  term TEXT NOT NULL,
  ipa TEXT NOT NULL,
  part_of_speech TEXT NOT NULL,
  register TEXT NOT NULL,
  nuance_vi TEXT NOT NULL,
  example_en TEXT NOT NULL,
  example_vi TEXT NOT NULL,
  cloze_prompt TEXT NOT NULL,
  cue_vi TEXT NOT NULL,
  tags_json TEXT NOT NULL DEFAULT '[]',
  audio_us_key TEXT,
  audio_uk_key TEXT,
  source_query TEXT,
  created_at TEXT NOT NULL,
  updated_at TEXT NOT NULL,
  deleted_at TEXT
);

CREATE TABLE IF NOT EXISTS fsrs_states (
  card_id TEXT PRIMARY KEY,
  due_at TEXT NOT NULL,
  stability REAL NOT NULL DEFAULT 0,
  difficulty REAL NOT NULL DEFAULT 0,
  elapsed_days INTEGER NOT NULL DEFAULT 0,
  scheduled_days INTEGER NOT NULL DEFAULT 0,
  reps INTEGER NOT NULL DEFAULT 0,
  lapses INTEGER NOT NULL DEFAULT 0,
  state INTEGER NOT NULL DEFAULT 0,
  last_review_at TEXT,
  updated_at TEXT NOT NULL,
  FOREIGN KEY (card_id) REFERENCES cards(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS review_logs (
  id TEXT PRIMARY KEY,
  card_id TEXT NOT NULL,
  mode TEXT NOT NULL CHECK (mode IN ('recall', 'cloze', 'apply')),
  rating INTEGER NOT NULL CHECK (rating BETWEEN 1 AND 4),
  user_sentence TEXT,
  ai_feedback_json TEXT,
  reviewed_at TEXT NOT NULL,
  FOREIGN KEY (card_id) REFERENCES cards(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS lookup_history (
  id TEXT PRIMARY KEY,
  query TEXT NOT NULL,
  mode TEXT NOT NULL CHECK (mode IN ('vi_concept', 'vi_situation', 'en_explain')),
  response_json TEXT NOT NULL,
  created_at TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS tts_cache (
  audio_key TEXT PRIMARY KEY,
  text TEXT NOT NULL,
  accent TEXT NOT NULL CHECK (accent IN ('us', 'uk')),
  voice_name TEXT NOT NULL,
  content_type TEXT NOT NULL DEFAULT 'audio/mpeg',
  byte_size INTEGER NOT NULL,
  created_at TEXT NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_cards_updated_at ON cards(updated_at);
CREATE INDEX IF NOT EXISTS idx_fsrs_due_at ON fsrs_states(due_at);
CREATE INDEX IF NOT EXISTS idx_fsrs_updated_at ON fsrs_states(updated_at);
CREATE INDEX IF NOT EXISTS idx_review_logs_card_id ON review_logs(card_id);
CREATE INDEX IF NOT EXISTS idx_review_logs_reviewed_at ON review_logs(reviewed_at);
CREATE INDEX IF NOT EXISTS idx_lookup_history_created_at ON lookup_history(created_at);
