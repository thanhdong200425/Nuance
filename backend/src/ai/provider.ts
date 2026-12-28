import { ZodError, type ZodTypeAny, type output } from "zod";
import type { Env } from "../env";
import {
  ApplyEvaluateResponseSchema,
  FrameExtractResponseSchema,
  LearnSessionAiPayloadSchema,
  LookupPayloadSchema,
  type ApplyEvaluateRequest,
  type ApplyEvaluateResponse,
  type FrameExtractRequest,
  type FrameExtractResponse,
  type LearnSessionAiPayload,
  type LookupPayload,
} from "../types";
import type { PlannedLearnCard } from "../learn/planner";
import { extractJsonObject, formatParseErrorExcerpt } from "./json";

export interface AIProvider {
  lookup(query: string): Promise<LookupPayload>;
  evaluateApply(input: ApplyEvaluateRequest): Promise<ApplyEvaluateResponse>;
  generateLearnSession(cards: PlannedLearnCard[]): Promise<LearnSessionAiPayload>;
  extractFrames(input: FrameExtractRequest): Promise<FrameExtractResponse>;
}

const LOOKUP_SYSTEM_PROMPT = `You are Nuance, a bilingual English-Vietnamese lexical coach for an advanced learner.
Return ONLY valid JSON matching this schema (no markdown fences):
{
  "mode": "vi_concept" | "vi_situation" | "en_explain",
  "candidates": [
    {
      "term": "natural English word/collocation/idiom",
      "ipa": "/.../",
      "partOfSpeech": "noun|verb|adj|adv|phrasal verb|idiom",
      "register": "short Vietnamese label e.g. Tự nhiên / Gọn nhẹ",
      "registerLevel": 1 | 2 | 3 | 4 | 5,
      "nuanceVi": "1-2 concise Vietnamese sentences explaining exact nuance & when to use it",
      "exampleEn": "natural modern example sentence",
      "exampleVi": "natural Vietnamese translation",
      "clozePrompt": "example sentence with target expression replaced by ______",
      "cueVi": "short Vietnamese situational cue to recall the expression without giving it away",
      "suggestedTags": ["Work", "Casual", "Idiom", "Tech"]
    }
  ],
  "situationSentences": [
    {
      "tone": "casual" | "work" | "concise",
      "sentenceEn": "complete natural response",
      "sentenceVi": "Vietnamese meaning",
      "highlightedPhrases": ["key reusable phrase inside sentenceEn"]
    }
  ],
  "comparisonNoteVi": "short Vietnamese comparison distinguishing the top candidates"
}
Rules:
- Classify "vi_concept" for Vietnamese words/concepts (provide 3-4 nuanced candidates, omit situationSentences).
- Classify "vi_situation" for Vietnamese communication scenarios (provide 3 situationSentences + extract reusable phrases into candidates).
- Classify "en_explain" for English words/phrases (explain the real nuance deeply + 1-2 close alternatives in candidates).
- "registerLevel" says who the expression is for: 1 = very casual or slang (close friends), 2 = casual (friends, close colleagues), 3 = neutral (anyone, spoken or written), 4 = work (email, meetings, reports), 5 = formal (contracts, official letters, essays). Judge each candidate on its own. Do not spread candidates across levels to fill the scale.
- For "vi_situation", every highlightedPhrases entry must be the "term" of one candidate, spelled as it appears in sentenceEn.
- Prefer natural modern phrasing over literal word-for-word translation.
- Output strictly valid RFC 8259 JSON. Never place unescaped ASCII double quotes (") inside string values — use single quotes '...' or curly quotes “...” when quoting words/phrases, and verify commas between every object in arrays.`;

const APPLY_SYSTEM_PROMPT = `You are Nuance, a supportive English writing coach grading a learner's sentence.
Return ONLY valid JSON matching this schema (no markdown fences):
{
  "score": 0 to 10 number,
  "verdict": "short Vietnamese verdict e.g. Hiểu ý, chưa tự nhiên",
  "diffBefore": "exact awkward/incorrect phrase from userSentence (or 'cách dùng hiện tại' if good)",
  "diffAfter": "natural replacement phrase",
  "explanationVi": "concise, practical Vietnamese explanation",
  "polishedEn": "natural native-sounding sentence preserving the learner's intent",
  "recommendedRating": 1 | 2 | 3 | 4
}
Rating guide (FSRS & Mastery promotion):
- Score >= 9.0 -> recommendedRating 4 (Easy: idiomatic, effortless, accurate nuance & register)
- Score 8.0 to 8.9 -> recommendedRating 3 (Good: natural, accurate grammar, meaning, and register)
- Score 5.0 to 7.9 -> recommendedRating 2 (Hard: understandable but noticeable grammar, collocation, or register mismatch)
- Score < 5.0 -> recommendedRating 1 (Again: wrong meaning, missing target expression, or unnatural rewrite required)

If the prompt specifies cardType="frame" (a Writing sentence frame):
- Evaluate Writing frame mastery strictly on:
  1. Accurate structural use of the target frame (slot placeholders like A, B, X%, [Country] adapted cleanly to the given mini-dataset/idea)
  2. Accuracy of numbers, relationships, and logic stated in contextPromptVi
  3. Grammar, prepositions, and punctuation (e.g., "at X%", "by X percentage points", comma before "followed by", parallel structure)
  4. Natural academic/writing register
- In polishedEn, provide a crisp Band 8.5 academic sentence preserving the learner's data/intent.
- Explain clearly in Vietnamese which structural piece or preposition needs fixing.
- Output strictly valid RFC 8259 JSON. Never place unescaped ASCII double quotes (") inside string values — use single quotes '...' or curly quotes “...” when quoting words/phrases.`;

const LEARN_SESSION_SYSTEM_PROMPT = `You are Nuance, a bilingual English-Vietnamese lexical coach generating a 1-to-5 card adaptive Learn Mode batch.
Return ONLY valid JSON matching this schema (no markdown fences):
{
  "items": [
    {
      "cardId": "exact cardId from input",
      "exerciseType": "exact assigned exerciseType from input",
      "sentenceEn": "brand new natural modern English sentence using the target expression (inflected naturally if grammar requires it)",
      "blankedSentenceEn": "exact sentenceEn with the target expression replaced by ______",
      "sentenceVi": "natural Vietnamese translation of sentenceEn",
      "expectedAnswer": "exact form of the target expression as it appears in sentenceEn",
      "acceptedAnswers": ["expectedAnswer"],
      "contextPromptVi": "short vivid Vietnamese situational cue matching the register, without leaking English words",
      "grammarHintVi": "concise Vietnamese grammar hint if inflected (e.g. 'Chia quá khứ đơn' / 'Dạng số nhiều') or short usage hint",
      "explanationVi": "1-2 concise Vietnamese sentences explaining why this expression fits this context & register",
      "options": [
        { "id": "a", "labelVi": "short Vietnamese meaning/nuance", "nuanceNoteVi": "1 short phrase explaining why right or why wrong/off-register" }
      ],
      "correctOptionId": "a" | "b" | "c" | "d" | null,
      "audioText": "sentenceEn for listen_choice/listen_type, otherwise null"
    }
  ]
}
Strict rules:
- Output ONE item per input card, preserving exact cardId and exerciseType.
- EVERY sentenceEn MUST be completely fresh and strictly DIFFERENT from the card's existing exampleEn (new topic, new actors, new scenario).
- ALWAYS populate ALL core fields (sentenceEn, blankedSentenceEn, sentenceVi, expectedAnswer, acceptedAnswers, contextPromptVi, grammarHintVi, explanationVi) for EVERY card regardless of exerciseType, so instant mute fallback and retry drills work with zero extra calls.
- blankedSentenceEn MUST contain "______" (exactly 6 underscores) replacing expectedAnswer inside sentenceEn.
- Keep expectedAnswer concise (only the target expression as inflected in sentenceEn). Only include genuine grammatical/spelling equivalents in acceptedAnswers (do NOT put the uninflected base form in acceptedAnswers when the sentence requires tense/plural/gerund inflection).
- If exerciseType is "listen_choice":
  - Provide exactly 4 options with ids "a", "b", "c", "d".
  - 1 option captures the true nuance/meaning in this sentence; the other 3 are plausible wrong-nuance or wrong-register distractors.
  - Each option must include a concise nuanceNoteVi explaining why it matches or why it is off.
  - Vary correctOptionId across a/b/c/d across cards.
  - Set audioText to sentenceEn.
- If exerciseType is "listen_type":
  - Set options to null, correctOptionId to null, audioText to sentenceEn.
- If exerciseType is "guided_cloze", "typing_cloze", or "contextual_apply":
  - Set options to null, correctOptionId to null, audioText to null.
- For "contextual_apply" (and every card's contextPromptVi): describe a concrete, realistic Vietnamese communication situation matching the card's register/level (who you are talking to, goal, tone), WITHOUT revealing the English term or giving away a word-for-word translation.
- Keep explanations crisp, warm, and practical for an advanced Vietnamese learner of English.

Special rules when input card has cardType === "frame" (a reusable Writing sentence frame, where term is the frame skeleton and referenceCueVi is its rhetorical function):
- ALWAYS invent a brand-new, concrete writing mini-dataset or concrete argument (numbers, countries/categories, topic strictly different from avoidExampleEn).
- If exerciseType is "frame_cloze":
  - sentenceEn MUST apply the frame naturally to the new concrete mini-dataset/idea.
  - expectedAnswer MUST be ONLY the concise core structural connector/grammar skeleton (2 to 5 words, e.g. "followed by", "which was nearly double", "outpaced men by", "shared the same figure, at"), NOT the entire sentence.
  - blankedSentenceEn MUST be exact sentenceEn with ONLY expectedAnswer replaced by "______".
  - contextPromptVi states the rhetorical function + concrete mini data in Vietnamese.
  - options: null, correctOptionId: null, audioText: null.
- If exerciseType is "guided_frame_apply":
  - sentenceEn is an ideal model sentence applying the frame to the new data (used as reference).
  - blankedSentenceEn can be sentenceEn with the core connector replaced by "______" (for fallback retry drills!).
  - expectedAnswer is the concise core structural connector (2 to 5 words).
  - contextPromptVi gives the concrete mini-dataset or writing argument + rhetorical goal in Vietnamese (the UI displays the frame skeleton separately).
  - options: null, correctOptionId: null, audioText: null.
- If exerciseType is "blind_frame_apply":
  - sentenceEn is an ideal model sentence applying the frame to the new data (used as reference).
  - blankedSentenceEn can be sentenceEn with the core connector replaced by "______".
  - expectedAnswer is the concise core structural connector (2 to 5 words).
  - contextPromptVi gives the concrete mini-dataset or writing argument + rhetorical goal in Vietnamese WITHOUT leaking any English keywords from the frame skeleton.
  - options: null, correctOptionId: null, audioText: null.
- Output strictly valid RFC 8259 JSON. Never place unescaped ASCII double quotes (") inside string values — use single quotes '...' or curly quotes “...” when quoting words/phrases, and verify commas between every object in arrays.`;

const FRAME_EXTRACT_SYSTEM_PROMPT = `You are Nuance, a bilingual English-Vietnamese academic writing coach helping a learner save reusable Writing sentence frames ("khung câu xương sống") for IELTS Writing, essays, and reports.
Return ONLY valid JSON matching this schema (no markdown fences):
{
  "frames": [
    {
      "frame": "reusable English sentence skeleton with placeholders like A, B, C, X%, Y%, [Country], [Topic]",
      "functionVi": "short Vietnamese label describing when to use this frame (e.g. 'Xếp hạng nối tiếp 3 đối tượng')",
      "category": "short category e.g. 'Task 1 · So sánh' or 'Task 1 · Xu hướng' or 'Task 2 · Nhượng bộ'",
      "register": "short Vietnamese label e.g. 'Học thuật / Writing'",
      "registerLevel": 5,
      "nuanceVi": "1-2 concise Vietnamese sentences on grammar traps, prepositions, punctuation, and when to reach for this frame",
      "exampleEn": "one complete natural modern example sentence with realistic concrete data/ideas",
      "exampleVi": "natural Vietnamese translation of exampleEn",
      "clozePrompt": "exact exampleEn with the single core structural connector (2-5 words, e.g. 'followed by') replaced by ______",
      "suggestedTags": ["Writing", "Task1", "Comparison"]
    }
  ]
}
Rules:
- Maximum 12 frames.
- If the input is a bulleted/numbered list or multi-line note of frames (e.g., Vietnamese label followed by an English template): create ONE item per frame, preserving placeholders (A, B, X%, [Country]...) and the Vietnamese rhetorical function.
- If the input is 1 or more concrete exemplary English writing sentences: keep the original sentence as exampleEn (or lightly polished if needed), abstract a clean reusable skeleton with placeholders into frame, explain why it works in nuanceVi, and create clozePrompt by replacing its core structural connector (2-5 words) with ______.
- Always include "Writing" as the first tag in suggestedTags, plus 1-2 short topic tags (no # prefix).
- clozePrompt MUST contain "______" (exactly 6 underscores).
- Default registerLevel to 5 for academic/IELTS Writing, or 4 for workplace reports/emails.
- Output strictly valid RFC 8259 JSON. Never place unescaped ASCII double quotes (") inside string values — use single quotes '...' or curly quotes “...” when quoting words/phrases, and verify commas between every object in arrays.`;

function formatApplyPrompt(input: ApplyEvaluateRequest): string {
  const lines = [
    `Target expression: ${input.term}`,
    `Context task (Vietnamese): ${input.contextPromptVi}`,
  ];
  if (input.cardType) {
    lines.push(`Card type: ${input.cardType}`);
  }
  if (input.exerciseType) {
    lines.push(`Exercise type: ${input.exerciseType}`);
  }
  if (input.register) {
    lines.push(`Expected register: ${input.register}`);
  }
  if (input.registerLevel != null) {
    lines.push(`Expected registerLevel (1=very casual .. 5=formal): ${input.registerLevel}`);
  }
  if (input.nuanceVi) {
    lines.push(`Target nuance (Vietnamese): ${input.nuanceVi}`);
  }
  lines.push(`Learner sentence: ${input.userSentence}`);
  return lines.join("\n");
}

function formatExtractFramesPrompt(input: FrameExtractRequest): string {
  const lines: string[] = [];
  if (input.contextHint?.trim()) {
    lines.push(`Context hint: ${input.contextHint.trim()}`);
  }
  lines.push("Extract reusable Writing sentence frames from the text below:");
  lines.push(input.input);
  return lines.join("\n\n");
}

function formatLearnSessionPrompt(cards: PlannedLearnCard[]): string {
  const payload = cards.map(({ card, exerciseType }) => ({
    cardId: card.cardId,
    cardType: card.cardType ?? "vocab",
    exerciseType,
    term: card.term,
    partOfSpeech: card.partOfSpeech,
    register: card.register,
    registerLevel: card.registerLevel ?? null,
    nuanceVi: card.nuanceVi,
    avoidExampleEn: card.exampleEn,
    referenceCueVi: card.cueVi,
    masteryStage: card.masteryStage,
    stageStreak: card.stageStreak,
  }));
  return `Generate one Learn Mode exercise per card in JSON for these ${cards.length} cards:\n${JSON.stringify(payload, null, 2)}`;
}

const STRICT_JSON_RETRY_SUFFIX =
  "\n\nIMPORTANT: Your previous response was not valid JSON. Return ONLY strictly valid RFC 8259 JSON with no markdown fences. Do NOT use unescaped ASCII double quotes (\") inside string values (use single quotes '...' instead), and ensure every element in arrays is separated by a comma.";

class GeminiProvider implements AIProvider {
  private readonly apiKey: string;
  private readonly model: string;

  constructor(apiKey: string, model: string) {
    this.apiKey = apiKey;
    this.model = model;
  }

  private async generateRawText(systemPrompt: string, userPrompt: string): Promise<{ rawText: string; stopReason?: string }> {
    const endpoint = `https://generativelanguage.googleapis.com/v1beta/models/${encodeURIComponent(this.model)}:generateContent?key=${encodeURIComponent(this.apiKey)}`;
    const response = await fetch(endpoint, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        systemInstruction: { parts: [{ text: systemPrompt }] },
        contents: [{ role: "user", parts: [{ text: userPrompt }] }],
        generationConfig: {
          temperature: 0.4,
          responseMimeType: "application/json",
        },
      }),
    });

    if (!response.ok) {
      const text = await response.text();
      throw new Error(`Gemini API error (${response.status}): ${text}`);
    }

    const data = (await response.json()) as {
      candidates?: Array<{
        finishReason?: string;
        content?: { parts?: Array<{ text?: string }> };
      }>;
    };
    const rawText = data.candidates?.[0]?.content?.parts?.[0]?.text;
    if (!rawText) {
      throw new Error("Gemini API returned an empty response.");
    }
    return { rawText, stopReason: data.candidates?.[0]?.finishReason };
  }

  private async generateParsedJson<S extends ZodTypeAny>(
    systemPrompt: string,
    userPrompt: string,
    schema: S,
    taskName: string,
  ): Promise<output<S>> {
    let lastError: unknown;
    for (let attempt = 1; attempt <= 2; attempt++) {
      const prompt = attempt === 1 ? userPrompt : userPrompt + STRICT_JSON_RETRY_SUFFIX;
      const { rawText, stopReason } = await this.generateRawText(systemPrompt, prompt);
      if (stopReason === "MAX_TOKENS") {
        console.warn("Gemini response truncated at MAX_TOKENS:", { taskName, attempt, rawLength: rawText.length });
      }
      try {
        const parsedObj = extractJsonObject(rawText);
        return schema.parse(parsedObj);
      } catch (err) {
        if (!(err instanceof SyntaxError) && !(err instanceof ZodError)) {
          throw err;
        }
        lastError = err;
        console.error("AI JSON parse/validation failed:", {
          provider: "gemini",
          taskName,
          attempt,
          stopReason,
          rawLength: rawText.length,
          error: err instanceof Error ? err.message : String(err),
          excerpt: formatParseErrorExcerpt(rawText, err),
        });
      }
    }
    throw lastError;
  }

  async lookup(query: string): Promise<LookupPayload> {
    return this.generateParsedJson(LOOKUP_SYSTEM_PROMPT, `Query: ${query}`, LookupPayloadSchema, "lookup");
  }

  async evaluateApply(input: ApplyEvaluateRequest): Promise<ApplyEvaluateResponse> {
    return this.generateParsedJson(APPLY_SYSTEM_PROMPT, formatApplyPrompt(input), ApplyEvaluateResponseSchema, "apply");
  }

  async generateLearnSession(cards: PlannedLearnCard[]): Promise<LearnSessionAiPayload> {
    return this.generateParsedJson(
      LEARN_SESSION_SYSTEM_PROMPT,
      formatLearnSessionPrompt(cards),
      LearnSessionAiPayloadSchema,
      "learn",
    );
  }

  async extractFrames(input: FrameExtractRequest): Promise<FrameExtractResponse> {
    return this.generateParsedJson(
      FRAME_EXTRACT_SYSTEM_PROMPT,
      formatExtractFramesPrompt(input),
      FrameExtractResponseSchema,
      "extract_frames",
    );
  }
}

class ClaudeProvider implements AIProvider {
  private readonly apiKey: string;
  private readonly model: string;

  constructor(apiKey: string, model: string) {
    this.apiKey = apiKey;
    this.model = model;
  }

  private async generateRawText(
    systemPrompt: string,
    userPrompt: string,
    maxTokens = 4096,
  ): Promise<{ rawText: string; stopReason?: string }> {
    const requestBody: Record<string, unknown> = {
      model: this.model,
      max_tokens: maxTokens,
      system: systemPrompt,
      messages: [{ role: "user", content: userPrompt }],
    };
    if (this.model.startsWith("claude-haiku-5")) {
      requestBody.output_config = { effort: "low" };
    }

    const response = await fetch("https://api.anthropic.com/v1/messages", {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        "x-api-key": this.apiKey,
        "anthropic-version": "2023-06-01",
      },
      body: JSON.stringify(requestBody),
    });

    if (!response.ok) {
      const text = await response.text();
      throw new Error(`Claude API error (${response.status}): ${text}`);
    }

    const data = (await response.json()) as {
      stop_reason?: string;
      content?: Array<{ type: string; text?: string }>;
    };
    const rawText = data.content?.find((block) => block.type === "text")?.text;
    if (!rawText) {
      throw new Error("Claude API returned an empty response.");
    }
    return { rawText, stopReason: data.stop_reason };
  }

  private async generateParsedJson<S extends ZodTypeAny>(
    systemPrompt: string,
    userPrompt: string,
    schema: S,
    maxTokens: number,
    taskName: string,
  ): Promise<output<S>> {
    let lastError: unknown;
    for (let attempt = 1; attempt <= 2; attempt++) {
      const prompt = attempt === 1 ? userPrompt : userPrompt + STRICT_JSON_RETRY_SUFFIX;
      const { rawText, stopReason } = await this.generateRawText(systemPrompt, prompt, maxTokens);
      if (stopReason === "max_tokens") {
        console.warn("Claude response truncated at max_tokens:", { taskName, attempt, rawLength: rawText.length });
      }
      try {
        const parsedObj = extractJsonObject(rawText);
        return schema.parse(parsedObj);
      } catch (err) {
        if (!(err instanceof SyntaxError) && !(err instanceof ZodError)) {
          throw err;
        }
        lastError = err;
        console.error("AI JSON parse/validation failed:", {
          provider: "claude",
          taskName,
          attempt,
          stopReason,
          rawLength: rawText.length,
          error: err instanceof Error ? err.message : String(err),
          excerpt: formatParseErrorExcerpt(rawText, err),
        });
      }
    }
    throw lastError;
  }

  async lookup(query: string): Promise<LookupPayload> {
    return this.generateParsedJson(LOOKUP_SYSTEM_PROMPT, `Query: ${query}`, LookupPayloadSchema, 4096, "lookup");
  }

  async evaluateApply(input: ApplyEvaluateRequest): Promise<ApplyEvaluateResponse> {
    return this.generateParsedJson(
      APPLY_SYSTEM_PROMPT,
      formatApplyPrompt(input),
      ApplyEvaluateResponseSchema,
      4096,
      "apply",
    );
  }

  async generateLearnSession(cards: PlannedLearnCard[]): Promise<LearnSessionAiPayload> {
    return this.generateParsedJson(
      LEARN_SESSION_SYSTEM_PROMPT,
      formatLearnSessionPrompt(cards),
      LearnSessionAiPayloadSchema,
      8192,
      "learn",
    );
  }

  async extractFrames(input: FrameExtractRequest): Promise<FrameExtractResponse> {
    return this.generateParsedJson(
      FRAME_EXTRACT_SYSTEM_PROMPT,
      formatExtractFramesPrompt(input),
      FrameExtractResponseSchema,
      8192,
      "extract_frames",
    );
  }
}

export function createAIProvider(env: Env, task: "lookup" | "apply" | "learn"): AIProvider {
  const providerName = (task === "apply" ? env.APPLY_AI_PROVIDER : env.AI_PROVIDER) || "claude";
  if (providerName === "gemini") {
    if (!env.GEMINI_API_KEY) {
      throw new Error("GEMINI_API_KEY is required when provider is 'gemini'.");
    }
    return new GeminiProvider(env.GEMINI_API_KEY, env.GEMINI_MODEL || "gemini-2.5-flash");
  }

  if (!env.ANTHROPIC_API_KEY) {
    throw new Error("ANTHROPIC_API_KEY is required when provider is 'claude'.");
  }
  return new ClaudeProvider(env.ANTHROPIC_API_KEY, env.CLAUDE_MODEL || "claude-haiku-5-5");
}
