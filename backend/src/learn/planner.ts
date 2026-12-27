import type {
  LearnExerciseItem,
  LearnExerciseType,
  LearnSessionCardInput,
} from "../types";

export interface PlannedLearnCard {
  card: LearnSessionCardInput;
  exerciseType: LearnExerciseType;
}

const BLANK_MARKER = "______";

export function assignExerciseTypes(
  cards: LearnSessionCardInput[],
  audioEnabled: boolean,
): PlannedLearnCard[] {
  let passiveIdx = 0;
  let promptedIdx = 0;
  let activeIdx = 0;

  return cards.map((card) => {
    let exerciseType: LearnExerciseType;

    switch (card.masteryStage) {
      case "passive": {
        if (!audioEnabled) {
          exerciseType = "guided_cloze";
        } else {
          // Alternate listen_choice and guided_cloze across passive cards, flipping start by streak.
          const preferListen =
            card.stageStreak === 0 ? passiveIdx % 2 === 0 : passiveIdx % 2 === 1;
          exerciseType = preferListen ? "listen_choice" : "guided_cloze";
        }
        passiveIdx += 1;
        break;
      }

      case "prompted": {
        if (card.stageStreak >= 1) {
          exerciseType = "contextual_apply";
        } else if (audioEnabled && promptedIdx % 2 === 1) {
          exerciseType = "listen_type";
        } else {
          exerciseType = "typing_cloze";
        }
        promptedIdx += 1;
        break;
      }

      case "active": {
        if (audioEnabled && activeIdx % 3 === 2) {
          exerciseType = "listen_type";
        } else {
          exerciseType = "contextual_apply";
        }
        activeIdx += 1;
        break;
      }
    }

    return { card, exerciseType };
  });
}

function escapeRegExp(value: string): string {
  return value.replace(/[.*+?^${}()|[\]\\]/g, "\\$&");
}

function ensureBlankedSentence(
  sentenceEn: string,
  blankedSentenceEn: string,
  expectedAnswer: string,
  fallbackTerm: string,
): string {
  const cleaned = blankedSentenceEn.trim();
  if (cleaned.includes(BLANK_MARKER)) {
    return cleaned;
  }
  if (cleaned.includes("___")) {
    return cleaned.replace(/_{3,}/g, BLANK_MARKER);
  }

  for (const candidate of [expectedAnswer.trim(), fallbackTerm.trim()]) {
    if (!candidate) continue;
    const regex = new RegExp(`\\b${escapeRegExp(candidate)}\\b`, "i");
    if (regex.test(sentenceEn)) {
      return sentenceEn.replace(regex, BLANK_MARKER);
    }
    const lowerIdx = sentenceEn.toLowerCase().indexOf(candidate.toLowerCase());
    if (lowerIdx !== -1) {
      return (
        sentenceEn.slice(0, lowerIdx) +
        BLANK_MARKER +
        sentenceEn.slice(lowerIdx + candidate.length)
      );
    }
  }

  return `${BLANK_MARKER} (${sentenceEn.trim()})`;
}

function normalizeAcceptedAnswers(
  expectedAnswer: string,
  rawAccepted: string[],
): string[] {
  const expected = expectedAnswer.trim();
  const seen = new Set<string>();
  const result: string[] = [];

  for (const value of [expected, ...rawAccepted]) {
    const trimmed = value.trim();
    if (!trimmed) continue;
    const key = trimmed.toLowerCase();
    if (!seen.has(key)) {
      seen.add(key);
      result.push(trimmed);
    }
  }

  return result;
}

export function sanitizeLearnItems(
  plannedCards: PlannedLearnCard[],
  rawItems: LearnExerciseItem[],
): LearnExerciseItem[] {
  const rawByCardId = new Map<string, LearnExerciseItem>();
  for (const item of rawItems) {
    if (!rawByCardId.has(item.cardId)) {
      rawByCardId.set(item.cardId, item);
    }
  }

  return plannedCards.map((planned, index) => {
    const raw = rawByCardId.get(planned.card.cardId) ?? rawItems[index];
    if (!raw) {
      throw new Error(`AI response omitted learn item for cardId=${planned.card.cardId}`);
    }

    const expectedAnswer = raw.expectedAnswer.trim() || planned.card.term;
    const sentenceEn = raw.sentenceEn.trim();
    const blankedSentenceEn = ensureBlankedSentence(
      sentenceEn,
      raw.blankedSentenceEn,
      expectedAnswer,
      planned.card.term,
    );
    const acceptedAnswers = normalizeAcceptedAnswers(expectedAnswer, raw.acceptedAnswers ?? []);

    let exerciseType = planned.exerciseType;
    let options = raw.options ?? null;
    let correctOptionId = raw.correctOptionId ?? null;

    if (exerciseType === "listen_choice") {
      const validOptions =
        Array.isArray(options) &&
        options.length === 4 &&
        options.every((opt) => opt.id.trim().length > 0 && opt.labelVi.trim().length > 0) &&
        new Set(options.map((opt) => opt.id)).size === 4;
      const validCorrect =
        typeof correctOptionId === "string" &&
        validOptions &&
        options!.some((opt) => opt.id === correctOptionId);

      if (!validOptions || !validCorrect) {
        exerciseType = "guided_cloze";
        options = null;
        correctOptionId = null;
      }
    } else {
      options = null;
      correctOptionId = null;
    }

    const needsAudio = exerciseType === "listen_choice" || exerciseType === "listen_type";
    const audioText = needsAudio ? (raw.audioText?.trim() || sentenceEn) : null;

    return {
      cardId: planned.card.cardId,
      exerciseType,
      sentenceEn,
      blankedSentenceEn,
      sentenceVi: raw.sentenceVi.trim(),
      expectedAnswer,
      acceptedAnswers,
      contextPromptVi: raw.contextPromptVi.trim() || planned.card.cueVi || raw.sentenceVi.trim(),
      grammarHintVi: (raw.grammarHintVi ?? "").trim(),
      explanationVi: raw.explanationVi.trim(),
      options,
      correctOptionId,
      audioText,
      audioKey: null,
      audioUrl: null,
    };
  });
}
