import { Hono } from "hono";
import type { Env } from "../env";
import {
  SyncRequestSchema,
  type CardRecord,
  type FsrsStateRecord,
  type ReviewLogRecord,
} from "../types";

export const syncRoute = new Hono<{ Bindings: Env }>();

interface CardRow {
  id: string;
  term: string;
  card_type: "vocab" | "frame";
  ipa: string;
  part_of_speech: string;
  register: string;
  register_level: number | null;
  nuance_vi: string;
  example_en: string;
  example_vi: string;
  cloze_prompt: string;
  cue_vi: string;
  tags_json: string;
  audio_us_key: string | null;
  audio_uk_key: string | null;
  source_query: string | null;
  created_at: string;
  updated_at: string;
  deleted_at: string | null;
}

interface FsrsRow {
  card_id: string;
  due_at: string;
  stability: number;
  difficulty: number;
  elapsed_days: number;
  scheduled_days: number;
  reps: number;
  lapses: number;
  state: 0 | 1 | 2 | 3;
  last_review_at: string | null;
  updated_at: string;
  mastery_stage: "passive" | "prompted" | "active";
  stage_streak: number;
}

interface ReviewLogRow {
  id: string;
  card_id: string;
  mode: "recall" | "cloze" | "apply";
  exercise_type: string | null;
  rating: 1 | 2 | 3 | 4;
  user_sentence: string | null;
  ai_feedback_json: string | null;
  reviewed_at: string;
}

function mapCardRow(row: CardRow): CardRecord {
  let tags: string[] = [];
  try {
    const parsed = JSON.parse(row.tags_json);
    if (Array.isArray(parsed)) tags = parsed.filter((t): t is string => typeof t === "string");
  } catch {
    tags = [];
  }
  return {
    id: row.id,
    term: row.term,
    cardType: row.card_type ?? "vocab",
    ipa: row.ipa,
    partOfSpeech: row.part_of_speech,
    register: row.register,
    registerLevel: row.register_level,
    nuanceVi: row.nuance_vi,
    exampleEn: row.example_en,
    exampleVi: row.example_vi,
    clozePrompt: row.cloze_prompt,
    cueVi: row.cue_vi,
    tags,
    audioUsKey: row.audio_us_key,
    audioUkKey: row.audio_uk_key,
    sourceQuery: row.source_query,
    createdAt: row.created_at,
    updatedAt: row.updated_at,
    deletedAt: row.deleted_at,
  };
}

function mapFsrsRow(row: FsrsRow): FsrsStateRecord {
  return {
    cardId: row.card_id,
    dueAt: row.due_at,
    stability: row.stability,
    difficulty: row.difficulty,
    elapsedDays: row.elapsed_days,
    scheduledDays: row.scheduled_days,
    reps: row.reps,
    lapses: row.lapses,
    state: row.state,
    lastReviewAt: row.last_review_at,
    updatedAt: row.updated_at,
    masteryStage: row.mastery_stage ?? "passive",
    stageStreak: row.stage_streak ?? 0,
  };
}

function mapReviewLogRow(row: ReviewLogRow): ReviewLogRecord {
  return {
    id: row.id,
    cardId: row.card_id,
    mode: row.mode,
    exerciseType: row.exercise_type,
    rating: row.rating,
    userSentence: row.user_sentence,
    aiFeedbackJson: row.ai_feedback_json,
    reviewedAt: row.reviewed_at,
  };
}

syncRoute.post("/", async (c) => {
  const body = await c.req.json().catch(() => null);
  const parsed = SyncRequestSchema.safeParse(body);
  if (!parsed.success) {
    return c.json(
      {
        error: "bad_request",
        message: "Invalid sync payload.",
        details: parsed.error.flatten(),
      },
      400,
    );
  }

  const { lastSyncAt, upsertedCards, upsertedFsrsStates, newReviewLogs } = parsed.data;
  const statements: D1PreparedStatement[] = [];

  for (const card of upsertedCards) {
    if (card.cardType !== undefined) {
      statements.push(
        c.env.DB.prepare(
          `INSERT INTO cards (
            id, term, card_type, ipa, part_of_speech, register, register_level, nuance_vi, example_en, example_vi,
            cloze_prompt, cue_vi, tags_json, audio_us_key, audio_uk_key, source_query,
            created_at, updated_at, deleted_at
          ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
          ON CONFLICT(id) DO UPDATE SET
            term = excluded.term,
            card_type = excluded.card_type,
            ipa = excluded.ipa,
            part_of_speech = excluded.part_of_speech,
            register = excluded.register,
            register_level = COALESCE(excluded.register_level, cards.register_level),
            nuance_vi = excluded.nuance_vi,
            example_en = excluded.example_en,
            example_vi = excluded.example_vi,
            cloze_prompt = excluded.cloze_prompt,
            cue_vi = excluded.cue_vi,
            tags_json = excluded.tags_json,
            audio_us_key = excluded.audio_us_key,
            audio_uk_key = excluded.audio_uk_key,
            source_query = excluded.source_query,
            updated_at = excluded.updated_at,
            deleted_at = excluded.deleted_at
          WHERE excluded.updated_at > cards.updated_at`,
        ).bind(
          card.id,
          card.term,
          card.cardType,
          card.ipa,
          card.partOfSpeech,
          card.register,
          // Clients that do not know this field send nothing. COALESCE keeps the stored level.
          card.registerLevel ?? null,
          card.nuanceVi,
          card.exampleEn,
          card.exampleVi,
          card.clozePrompt,
          card.cueVi,
          JSON.stringify(card.tags),
          card.audioUsKey ?? null,
          card.audioUkKey ?? null,
          card.sourceQuery ?? null,
          card.createdAt,
          card.updatedAt,
          card.deletedAt ?? null,
        ),
      );
    } else {
      // Legacy clients omit cardType. Omitting it lets SQLite default 'vocab' apply on INSERT
      // and preserves existing 'frame' rows on UPDATE.
      statements.push(
        c.env.DB.prepare(
          `INSERT INTO cards (
            id, term, ipa, part_of_speech, register, register_level, nuance_vi, example_en, example_vi,
            cloze_prompt, cue_vi, tags_json, audio_us_key, audio_uk_key, source_query,
            created_at, updated_at, deleted_at
          ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
          ON CONFLICT(id) DO UPDATE SET
            term = excluded.term,
            ipa = excluded.ipa,
            part_of_speech = excluded.part_of_speech,
            register = excluded.register,
            register_level = COALESCE(excluded.register_level, cards.register_level),
            nuance_vi = excluded.nuance_vi,
            example_en = excluded.example_en,
            example_vi = excluded.example_vi,
            cloze_prompt = excluded.cloze_prompt,
            cue_vi = excluded.cue_vi,
            tags_json = excluded.tags_json,
            audio_us_key = excluded.audio_us_key,
            audio_uk_key = excluded.audio_uk_key,
            source_query = excluded.source_query,
            updated_at = excluded.updated_at,
            deleted_at = excluded.deleted_at
          WHERE excluded.updated_at > cards.updated_at`,
        ).bind(
          card.id,
          card.term,
          card.ipa,
          card.partOfSpeech,
          card.register,
          card.registerLevel ?? null,
          card.nuanceVi,
          card.exampleEn,
          card.exampleVi,
          card.clozePrompt,
          card.cueVi,
          JSON.stringify(card.tags),
          card.audioUsKey ?? null,
          card.audioUkKey ?? null,
          card.sourceQuery ?? null,
          card.createdAt,
          card.updatedAt,
          card.deletedAt ?? null,
        ),
      );
    }
  }

  for (const state of upsertedFsrsStates) {
    if (state.masteryStage !== undefined) {
      statements.push(
        c.env.DB.prepare(
          `INSERT INTO fsrs_states (
            card_id, due_at, stability, difficulty, elapsed_days, scheduled_days,
            reps, lapses, state, last_review_at, updated_at, mastery_stage, stage_streak
          ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
          ON CONFLICT(card_id) DO UPDATE SET
            due_at = excluded.due_at,
            stability = excluded.stability,
            difficulty = excluded.difficulty,
            elapsed_days = excluded.elapsed_days,
            scheduled_days = excluded.scheduled_days,
            reps = excluded.reps,
            lapses = excluded.lapses,
            state = excluded.state,
            last_review_at = excluded.last_review_at,
            updated_at = excluded.updated_at,
            mastery_stage = excluded.mastery_stage,
            stage_streak = excluded.stage_streak
          WHERE excluded.updated_at > fsrs_states.updated_at`,
        ).bind(
          state.cardId,
          state.dueAt,
          state.stability,
          state.difficulty,
          state.elapsedDays,
          state.scheduledDays,
          state.reps,
          state.lapses,
          state.state,
          state.lastReviewAt ?? null,
          state.updatedAt,
          state.masteryStage,
          state.stageStreak ?? 0,
        ),
      );
    } else {
      // Legacy clients (e.g. current macOS) omit masteryStage/stageStreak.
      // Omitting them lets SQLite defaults apply on INSERT and preserves server mastery on UPDATE.
      statements.push(
        c.env.DB.prepare(
          `INSERT INTO fsrs_states (
            card_id, due_at, stability, difficulty, elapsed_days, scheduled_days,
            reps, lapses, state, last_review_at, updated_at
          ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
          ON CONFLICT(card_id) DO UPDATE SET
            due_at = excluded.due_at,
            stability = excluded.stability,
            difficulty = excluded.difficulty,
            elapsed_days = excluded.elapsed_days,
            scheduled_days = excluded.scheduled_days,
            reps = excluded.reps,
            lapses = excluded.lapses,
            state = excluded.state,
            last_review_at = excluded.last_review_at,
            updated_at = excluded.updated_at
          WHERE excluded.updated_at > fsrs_states.updated_at`,
        ).bind(
          state.cardId,
          state.dueAt,
          state.stability,
          state.difficulty,
          state.elapsedDays,
          state.scheduledDays,
          state.reps,
          state.lapses,
          state.state,
          state.lastReviewAt ?? null,
          state.updatedAt,
        ),
      );
    }
  }

  for (const log of newReviewLogs) {
    statements.push(
      c.env.DB.prepare(
        `INSERT INTO review_logs (
          id, card_id, mode, exercise_type, rating, user_sentence, ai_feedback_json, reviewed_at
        ) VALUES (?, ?, ?, ?, ?, ?, ?, ?)
        ON CONFLICT(id) DO UPDATE SET
          rating = excluded.rating,
          exercise_type = COALESCE(excluded.exercise_type, review_logs.exercise_type)`,
      ).bind(
        log.id,
        log.cardId,
        log.mode,
        log.exerciseType ?? null,
        log.rating,
        log.userSentence ?? null,
        log.aiFeedbackJson ?? null,
        log.reviewedAt,
      ),
    );
  }

  if (statements.length > 0) {
    await c.env.DB.batch(statements);
  }

  const since = lastSyncAt ?? "1970-01-01T00:00:00.000Z";
  const serverTime = new Date().toISOString();

  const [cardsRes, fsrsRes, logsRes] = await Promise.all([
    c.env.DB.prepare(`SELECT * FROM cards WHERE updated_at > ? ORDER BY updated_at ASC`)
      .bind(since)
      .all<CardRow>(),
    c.env.DB.prepare(`SELECT * FROM fsrs_states WHERE updated_at > ? ORDER BY updated_at ASC`)
      .bind(since)
      .all<FsrsRow>(),
    c.env.DB.prepare(`SELECT * FROM review_logs WHERE reviewed_at > ? ORDER BY reviewed_at ASC`)
      .bind(since)
      .all<ReviewLogRow>(),
  ]);

  return c.json({
    serverTime,
    cards: (cardsRes.results ?? []).map(mapCardRow),
    fsrsStates: (fsrsRes.results ?? []).map(mapFsrsRow),
    reviewLogs: (logsRes.results ?? []).map(mapReviewLogRow),
  });
});
