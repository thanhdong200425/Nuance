import { z } from "zod";

export const AccentSchema = z.enum(["us", "uk"]);
export const LookupModeSchema = z.enum(["vi_concept", "vi_situation", "en_explain"]);
export const ReviewModeSchema = z.enum(["recall", "cloze", "apply"]);
export const CardTypeSchema = z.enum(["vocab", "frame"]);
export const MasteryStageSchema = z.enum(["passive", "prompted", "active"]);
export const LearnExerciseTypeSchema = z.enum([
  "listen_choice",
  "guided_cloze",
  "typing_cloze",
  "listen_type",
  "contextual_apply",
  "frame_cloze",
  "guided_frame_apply",
  "blind_frame_apply",
]);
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
  term: z.string().trim().min(1).max(500),
  contextPromptVi: z.string().trim().min(1).max(500),
  userSentence: z.string().trim().min(1).max(500),
  register: z.string().trim().max(120).optional(),
  registerLevel: RegisterLevelSchema.nullable().optional(),
  nuanceVi: z.string().trim().max(600).optional(),
  cardType: CardTypeSchema.optional(),
  exerciseType: LearnExerciseTypeSchema.optional(),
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

export const LearnSessionCardInputSchema = z.object({
  cardId: z.string().min(1),
  term: z.string().trim().min(1).max(500),
  cardType: CardTypeSchema.optional().default("vocab"),
  partOfSpeech: z.string().trim().max(80).default(""),
  register: z.string().trim().max(120).default(""),
  registerLevel: RegisterLevelSchema.nullable().optional(),
  nuanceVi: z.string().trim().min(1).max(600),
  exampleEn: z.string().trim().max(500).default(""),
  cueVi: z.string().trim().max(500).default(""),
  masteryStage: MasteryStageSchema.default("passive"),
  stageStreak: z.number().int().min(0).max(10).default(0),
});

export const LearnSessionRequestSchema = z.object({
  cards: z.array(LearnSessionCardInputSchema).min(1).max(5),
  preferredAccent: AccentSchema.optional().default("us"),
  audioEnabled: z.boolean().optional().default(true),
});

export const LearnExerciseOptionSchema = z.object({
  id: z.string().min(1),
  labelVi: z.string().min(1),
  nuanceNoteVi: z.string().default(""),
});

export const LearnExerciseItemSchema = z.object({
  cardId: z.string().min(1),
  exerciseType: LearnExerciseTypeSchema,
  sentenceEn: z.string().min(1),
  blankedSentenceEn: z.string().min(1),
  sentenceVi: z.string().min(1),
  expectedAnswer: z.string().min(1),
  acceptedAnswers: z.array(z.string().min(1)).default([]),
  contextPromptVi: z.string().min(1),
  grammarHintVi: z.string().default(""),
  explanationVi: z.string().min(1),
  options: z.array(LearnExerciseOptionSchema).nullable().optional(),
  correctOptionId: z.string().nullable().optional(),
  audioText: z.string().nullable().optional(),
  audioKey: z.string().nullable().optional(),
  audioUrl: z.string().nullable().optional(),
});

export const LearnSessionAiOptionSchema = z.object({
  id: z.string().nullish().transform((v) => v ?? ""),
  labelVi: z.string().nullish().transform((v) => v ?? ""),
  nuanceNoteVi: z.string().nullish().transform((v) => v ?? ""),
});

export const LearnSessionAiItemSchema = z.object({
  cardId: z.string().min(1),
  exerciseType: LearnExerciseTypeSchema.optional(),
  sentenceEn: z.string().trim().min(1),
  blankedSentenceEn: z.string().nullish().transform((v) => v ?? ""),
  sentenceVi: z.string().trim().min(1),
  expectedAnswer: z.string().nullish().transform((v) => v ?? ""),
  acceptedAnswers: z.array(z.string()).nullish().transform((v) => v ?? []),
  contextPromptVi: z.string().nullish().transform((v) => v ?? ""),
  grammarHintVi: z.string().nullish().transform((v) => v ?? ""),
  explanationVi: z.string().nullish().transform((v) => v ?? ""),
  options: z.array(LearnSessionAiOptionSchema).nullish(),
  correctOptionId: z.string().nullish(),
  audioText: z.string().nullish(),
});

export const LearnSessionAiPayloadSchema = z.object({
  items: z.array(LearnSessionAiItemSchema).min(1),
});

export const LearnSessionResponseSchema = z.object({
  sessionId: z.string().min(1),
  accent: AccentSchema,
  items: z.array(LearnExerciseItemSchema).min(1),
  createdAt: z.string().datetime(),
});

export const TtsRequestSchema = z.object({
  text: z.string().trim().min(1).max(300),
  accent: AccentSchema.default("us"),
});

export const FrameExtractRequestSchema = z.object({
  input: z.string().trim().min(1).max(4000),
  contextHint: z.string().trim().max(300).optional(),
});

export const ExtractedFrameSchema = z.object({
  frame: z.string().trim().min(1).max(500),
  functionVi: z.string().trim().min(1).max(300),
  category: z.string().trim().min(1).max(80).default("Writing"),
  register: z.string().trim().min(1).max(120).default("Học thuật / Writing"),
  registerLevel: RegisterLevelSchema.optional().catch(undefined),
  nuanceVi: z.string().trim().min(1).max(600),
  exampleEn: z.string().trim().min(1).max(500),
  exampleVi: z.string().trim().min(1).max(500),
  clozePrompt: z.string().trim().min(1).max(500),
  suggestedTags: z.array(z.string().trim().min(1)).default(["Writing"]),
});

export const FrameExtractResponseSchema = z.object({
  frames: z.array(ExtractedFrameSchema).min(1).max(12),
});

export const CardRecordSchema = z.object({
  id: z.string().min(1),
  term: z.string().min(1),
  cardType: CardTypeSchema.optional(),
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
  masteryStage: MasteryStageSchema.optional(),
  stageStreak: z.number().int().min(0).optional(),
});

export const ReviewLogRecordSchema = z.object({
  id: z.string().min(1),
  cardId: z.string().min(1),
  mode: ReviewModeSchema,
  exerciseType: z.string().nullable().optional(),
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
export type CardType = z.infer<typeof CardTypeSchema>;
export type MasteryStage = z.infer<typeof MasteryStageSchema>;
export type LearnExerciseType = z.infer<typeof LearnExerciseTypeSchema>;
export type LearnSessionCardInput = z.infer<typeof LearnSessionCardInputSchema>;
export type LearnSessionRequest = z.infer<typeof LearnSessionRequestSchema>;
export type LearnExerciseOption = z.infer<typeof LearnExerciseOptionSchema>;
export type LearnExerciseItem = z.infer<typeof LearnExerciseItemSchema>;
export type LearnSessionAiItem = z.infer<typeof LearnSessionAiItemSchema>;
export type LearnSessionAiPayload = z.infer<typeof LearnSessionAiPayloadSchema>;
export type LearnSessionResponse = z.infer<typeof LearnSessionResponseSchema>;
export type FrameExtractRequest = z.infer<typeof FrameExtractRequestSchema>;
export type ExtractedFrame = z.infer<typeof ExtractedFrameSchema>;
export type FrameExtractResponse = z.infer<typeof FrameExtractResponseSchema>;
export type CardRecord = z.infer<typeof CardRecordSchema>;
export type FsrsStateRecord = z.infer<typeof FsrsStateRecordSchema>;
export type ReviewLogRecord = z.infer<typeof ReviewLogRecordSchema>;
