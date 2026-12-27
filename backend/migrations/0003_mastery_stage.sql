-- Nuance Learn Mode v1: custom SLA mastery stages (passive -> prompted -> active)
-- Existing cards default to 'passive' with streak 0.
ALTER TABLE fsrs_states
  ADD COLUMN mastery_stage TEXT NOT NULL DEFAULT 'passive'
  CHECK (mastery_stage IN ('passive', 'prompted', 'active'));

ALTER TABLE fsrs_states
  ADD COLUMN stage_streak INTEGER NOT NULL DEFAULT 0;

-- Optional granular exercise type for analytics/debugging while keeping mode enum unchanged.
ALTER TABLE review_logs
  ADD COLUMN exercise_type TEXT;
