import type { Env } from "../env";
import {
  ApplyEvaluateResponseSchema,
  LookupPayloadSchema,
  type ApplyEvaluateRequest,
  type ApplyEvaluateResponse,
  type LookupPayload,
} from "../types";

export interface AIProvider {
  lookup(query: string): Promise<LookupPayload>;
  evaluateApply(input: ApplyEvaluateRequest): Promise<ApplyEvaluateResponse>;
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
Rating guide (FSRS): 1=Again (wrong meaning/missing target), 2=Hard (noticeable grammar/usage error), 3=Good (natural & accurate), 4=Easy (idiomatic & effortless).`;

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
    const prompt = [
      `Target expression: ${input.term}`,
      `Context task (Vietnamese): ${input.contextPromptVi}`,
      `Learner sentence: ${input.userSentence}`,
    ].join("\n");
    const raw = await this.generateJson(APPLY_SYSTEM_PROMPT, prompt);
    return ApplyEvaluateResponseSchema.parse(raw);
  }
}

class ClaudeProvider implements AIProvider {
  constructor(
    private readonly apiKey: string,
    private readonly model: string,
  ) {}

  private async generateJson(systemPrompt: string, userPrompt: string): Promise<unknown> {
    const requestBody: Record<string, unknown> = {
      model: this.model,
      max_tokens: 4096,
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
    const prompt = [
      `Target expression: ${input.term}`,
      `Context task (Vietnamese): ${input.contextPromptVi}`,
      `Learner sentence: ${input.userSentence}`,
    ].join("\n");
    const raw = await this.generateJson(APPLY_SYSTEM_PROMPT, prompt);
    return ApplyEvaluateResponseSchema.parse(raw);
  }
}

export function createAIProvider(env: Env, task: "lookup" | "apply"): AIProvider {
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
