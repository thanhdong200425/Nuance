import type { Env } from "../env";
import {
  ApplyEvaluateResponseSchema,
  LearnSessionAiPayloadSchema,
  LookupPayloadSchema,
  type ApplyEvaluateRequest,
  type ApplyEvaluateResponse,
  type LearnSessionAiPayload,
  type LookupPayload,
} from "../types";
import type { PlannedLearnCard } from "../learn/planner";

export interface AIProvider {
  lookup(query: string): Promise<LookupPayload>;
  evaluateApply(input: ApplyEvaluateRequest): Promise<ApplyEvaluateResponse>;
  generateLearnSession(cards: PlannedLearnCard[]): Promise<LearnSessionAiPayload>;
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
- Prefer natural modern phrasing over literal word-for-word translation.`;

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
- Score < 5.0 -> recommendedRating 1 (Again: wrong meaning, missing target expression, or unnatural rewrite required)`;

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
- Keep explanations crisp, warm, and practical for an advanced Vietnamese learner of English.`;

function formatApplyPrompt(input: ApplyEvaluateRequest): string {
  const lines = [
    `Target expression: ${input.term}`,
    `Context task (Vietnamese): ${input.contextPromptVi}`,
  ];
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

function formatLearnSessionPrompt(cards: PlannedLearnCard[]): string {
  const payload = cards.map(({ card, exerciseType }) => ({
    cardId: card.cardId,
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

function extractJsonObject(raw: string): unknown {
  const trimmed = raw.trim().replace(/^```(?:json)?\s*/i, "").replace(/\s*```$/, "");
  try {
    return JSON.parse(trimmed);
  } catch {
    const start = trimmed.indexOf("{");
    const end = trimmed.lastIndexOf("}");
    if (start !== -1 && end > start) {
      return JSON.parse(trimmed.slice(start, end + 1));
    }
    throw new Error("Model response did not contain a valid JSON object.");
  }
}

class GeminiProvider implements AIProvider {
  constructor(
    private readonly apiKey: string,
    private readonly model: string,
  ) {}

  private async generateJson(systemPrompt: string, userPrompt: string): Promise<unknown> {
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
      candidates?: Array<{ content?: { parts?: Array<{ text?: string }> } }>;
    };
    const rawText = data.candidates?.[0]?.content?.parts?.[0]?.text;
    if (!rawText) {
      throw new Error("Gemini API returned an empty response.");
    }
    return extractJsonObject(rawText);
  }

  async lookup(query: string): Promise<LookupPayload> {
    const raw = await this.generateJson(LOOKUP_SYSTEM_PROMPT, `Query: ${query}`);
    return LookupPayloadSchema.parse(raw);
  }

  async evaluateApply(input: ApplyEvaluateRequest): Promise<ApplyEvaluateResponse> {
    const raw = await this.generateJson(APPLY_SYSTEM_PROMPT, formatApplyPrompt(input));
    return ApplyEvaluateResponseSchema.parse(raw);
  }

  async generateLearnSession(cards: PlannedLearnCard[]): Promise<LearnSessionAiPayload> {
    const raw = await this.generateJson(LEARN_SESSION_SYSTEM_PROMPT, formatLearnSessionPrompt(cards));
    return LearnSessionAiPayloadSchema.parse(raw);
  }
}

class ClaudeProvider implements AIProvider {
  constructor(
    private readonly apiKey: string,
    private readonly model: string,
  ) {}

  private async generateJson(
    systemPrompt: string,
    userPrompt: string,
    maxTokens = 4096,
  ): Promise<unknown> {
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
      content?: Array<{ type: string; text?: string }>;
    };
    const rawText = data.content?.find((block) => block.type === "text")?.text;
    if (!rawText) {
      throw new Error("Claude API returned an empty response.");
    }
    return extractJsonObject(rawText);
  }

  async lookup(query: string): Promise<LookupPayload> {
    const raw = await this.generateJson(LOOKUP_SYSTEM_PROMPT, `Query: ${query}`);
    return LookupPayloadSchema.parse(raw);
  }

  async evaluateApply(input: ApplyEvaluateRequest): Promise<ApplyEvaluateResponse> {
    const raw = await this.generateJson(APPLY_SYSTEM_PROMPT, formatApplyPrompt(input));
    return ApplyEvaluateResponseSchema.parse(raw);
  }

  async generateLearnSession(cards: PlannedLearnCard[]): Promise<LearnSessionAiPayload> {
    const raw = await this.generateJson(
      LEARN_SESSION_SYSTEM_PROMPT,
      formatLearnSessionPrompt(cards),
      4096,
    );
    return LearnSessionAiPayloadSchema.parse(raw);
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
