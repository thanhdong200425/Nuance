import { z } from "zod";

export const AccentSchema = z.enum(["us", "uk"]);
export const LookupModeSchema = z.enum(["vi_concept", "vi_situation", "en_explain"]);
export const ReviewModeSchema = z.enum(["recall", "cloze", "apply"]);
export const RatingSchema = z.union([z.literal(1), z.literal(2), z.literal(3), z.literal(4)]);

export const LookupRequestSchema = z.object({
  query: z.string().trim().min(1).max(500),
  preferredAccent: AccentSchema.optional().default("us"),
});

// 1 = very casual, 2 = casual, 3 = neutral, 4 = work, 5 = formal.
export const RegisterLevelSchema = z.number().int().min(1).max(5);

export const LookupCandidateSchema = z.object({
  term: z.string().min(1),
  ipa: z.string().min(1),
  partOfSpeech: z.string().min(1),
  register: z.string().min(1),
  // A missing or invalid level must not fail the whole lookup. The apps show no level then.
  registerLevel: RegisterLevelSchema.optional().catch(undefined),
  nuanceVi: z.string().min(1),
  exampleEn: z.string().min(1),
  exampleVi: z.string().min(1),
  clozePrompt: z.string().min(1),
  cueVi: z.string().min(1),
  suggestedTags: z.array(z.string()).default([]),
});

export const SituationSentenceSchema = z.object({
  tone: z.enum(["casual", "work", "concise"]),
  sentenceEn: z.string().min(1),
  sentenceVi: z.string().min(1),
  highlightedPhrases: z.array(z.string()).default([]),
});

export const LookupPayloadSchema = z.object({
  mode: LookupModeSchema,
  candidates: z.array(LookupCandidateSchema).min(1),
  situationSentences: z.array(SituationSentenceSchema).optional(),
  comparisonNoteVi: z.string().min(1),
});

export const ApplyEvaluateRequestSchema = z.object({
  cardId: z.string().optional(),
  term: z.string().trim().min(1).max(200),
  contextPromptVi: z.string().trim().min(1).max(500),
  userSentence: z.string().trim().min(1).max(500),
});

export const ApplyEvaluateResponseSchema = z.object({
  score: z.number().min(0).max(10),
  verdict: z.string().min(1),
  diffBefore: z.string(),
  diffAfter: z.string(),
  explanationVi: z.string().min(1),
  polishedEn: z.string().min(1),
  recommendedRating: RatingSchema,
});

export const TtsRequestSchema = z.object({
  text: z.string().trim().min(1).max(300),
  accent: AccentSchema.default("us"),
});

export const CardRecordSchema = z.object({
  id: z.string().min(1),
  term: z.string().min(1),
  ipa: z.string(),
  partOfSpeech: z.string(),
  register: z.string(),
  registerLevel: RegisterLevelSchema.nullable().optional(),
  nuanceVi: z.string(),
  exampleEn: z.string(),
  exampleVi: z.string(),
  clozePrompt: z.string(),
  cueVi: z.string(),
  tags: z.array(z.string()),
  audioUsKey: z.string().nullable().optional(),
  audioUkKey: z.string().nullable().optional(),
  sourceQuery: z.string().nullable().optional(),
  createdAt: z.string().datetime(),
  updatedAt: z.string().datetime(),
  deletedAt: z.string().datetime().nullable().optional(),
});

export const FsrsStateRecordSchema = z.object({
  cardId: z.string().min(1),
  dueAt: z.string().datetime(),
  stability: z.number(),
  difficulty: z.number(),
  elapsedDays: z.number().int(),
  scheduledDays: z.number().int(),
  reps: z.number().int(),
  lapses: z.number().int(),
  state: z.union([z.literal(0), z.literal(1), z.literal(2), z.literal(3)]),
  lastReviewAt: z.string().datetime().nullable().optional(),
  updatedAt: z.string().datetime(),
});

export const ReviewLogRecordSchema = z.object({
  id: z.string().min(1),
  cardId: z.string().min(1),
  mode: ReviewModeSchema,
  rating: RatingSchema,
  userSentence: z.string().nullable().optional(),
  aiFeedbackJson: z.string().nullable().optional(),
  reviewedAt: z.string().datetime(),
});

export const SyncRequestSchema = z.object({
  lastSyncAt: z.string().datetime().nullable().optional(),
  upsertedCards: z.array(CardRecordSchema).default([]),
  upsertedFsrsStates: z.array(FsrsStateRecordSchema).default([]),
  newReviewLogs: z.array(ReviewLogRecordSchema).default([]),
});

export type LookupPayload = z.infer<typeof LookupPayloadSchema>;
export type ApplyEvaluateRequest = z.infer<typeof ApplyEvaluateRequestSchema>;
export type ApplyEvaluateResponse = z.infer<typeof ApplyEvaluateResponseSchema>;
export type CardRecord = z.infer<typeof CardRecordSchema>;
export type FsrsStateRecord = z.infer<typeof FsrsStateRecordSchema>;
export type ReviewLogRecord = z.infer<typeof ReviewLogRecordSchema>;
