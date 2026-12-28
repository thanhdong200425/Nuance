-- Nuance Writing Sentence Frames: distinguish vocabulary cards from writing sentence frames.
-- Existing cards default to 'vocab'.
ALTER TABLE cards
  ADD COLUMN card_type TEXT NOT NULL DEFAULT 'vocab'
  CHECK (card_type IN ('vocab', 'frame'));
