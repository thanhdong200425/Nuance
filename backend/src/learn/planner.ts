import type {
  LearnExerciseItem,
  LearnExerciseOption,
  LearnExerciseType,
  LearnSessionAiItem,
  LearnSessionCardInput,
} from "../types";

export interface PlannedLearnCard {
  card: LearnSessionCardInput;
  exerciseType: LearnExerciseType;
}

const BLANK_MARKER = "______";
const MAX_TTS_TEXT_LENGTH = 300;

export function assignExerciseTypes(
  cards: LearnSessionCardInput[],
  audioEnabled: boolean,
): PlannedLearnCard[] {
  let passiveIdx = 0;
  let promptedIdx = 0;
  let activeIdx = 0;

  return cards.map((card) => {
    let exerciseType: LearnExerciseType;

    if (card.cardType === "frame") {
      switch (card.masteryStage) {
        case "passive":
          exerciseType = card.stageStreak === 0 ? "frame_cloze" : "guided_frame_apply";
          break;
        case "prompted":
          exerciseType = card.stageStreak === 0 ? "guided_frame_apply" : "blind_frame_apply";
          break;
        case "active":
          exerciseType = "blind_frame_apply";
          break;
      }
      return { card, exerciseType };
    }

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

function normalizeApostrophes(value: string): string {
  return value.replace(/[’‘]/g, "'");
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

  const normalizedSentence = normalizeApostrophes(sentenceEn);
  for (const rawCandidate of [expectedAnswer.trim(), fallbackTerm.trim()]) {
    const candidate = normalizeApostrophes(rawCandidate);
    if (!candidate) continue;
    const regex = new RegExp(`\\b${escapeRegExp(candidate)}\\b`, "i");
    const match = regex.exec(normalizedSentence);
    if (match && match.index !== undefined) {
      return (
        sentenceEn.slice(0, match.index) +
        BLANK_MARKER +
        sentenceEn.slice(match.index + match[0].length)
      );
    }
    const lowerIdx = normalizedSentence.toLowerCase().indexOf(candidate.toLowerCase());
    if (lowerIdx !== -1) {
      return (
        sentenceEn.slice(0, lowerIdx) +
        BLANK_MARKER +
        sentenceEn.slice(lowerIdx + candidate.length)
      );
    }
  }

  return BLANK_MARKER;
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
  rawItems: LearnSessionAiItem[],
): LearnExerciseItem[] {
  const rawByCardId = new Map<string, LearnSessionAiItem>();
  for (const item of rawItems) {
    if (!rawByCardId.has(item.cardId)) {
      rawByCardId.set(item.cardId, item);
    }
  }

  return plannedCards.map((planned) => {
    const raw = rawByCardId.get(planned.card.cardId);
    if (!raw) {
      throw new Error(`AI response omitted learn item for cardId=${planned.card.cardId}`);
    }

    const isFrameApply =
      planned.exerciseType === "guided_frame_apply" ||
      planned.exerciseType === "blind_frame_apply";
    const expectedAnswer = raw.expectedAnswer.trim() || planned.card.term;
    const sentenceEn = raw.sentenceEn.trim();
    const blankedSentenceEn = isFrameApply
      ? (raw.blankedSentenceEn.trim() || sentenceEn)
      : ensureBlankedSentence(
          sentenceEn,
          raw.blankedSentenceEn,
          expectedAnswer,
          planned.card.term,
        );
    const acceptedAnswers = normalizeAcceptedAnswers(expectedAnswer, raw.acceptedAnswers ?? []);

    let exerciseType = planned.exerciseType;
    let options: LearnExerciseOption[] | null = null;
    let correctOptionId: string | null = null;

    if (exerciseType === "listen_choice") {
      const trimmedOptions = Array.isArray(raw.options)
        ? raw.options.map((opt) => ({
            id: opt.id.trim(),
            labelVi: opt.labelVi.trim(),
            nuanceNoteVi: opt.nuanceNoteVi.trim(),
          }))
        : null;
      const trimmedCorrectId = raw.correctOptionId?.trim() || null;
      const validOptions =
        trimmedOptions !== null &&
        trimmedOptions.length === 4 &&
        trimmedOptions.every((opt) => opt.id.length > 0 && opt.labelVi.length > 0) &&
        new Set(trimmedOptions.map((opt) => opt.id)).size === 4;
      const validCorrect =
        trimmedCorrectId !== null &&
        validOptions &&
        trimmedOptions!.some((opt) => opt.id === trimmedCorrectId);

      if (validOptions && validCorrect) {
        options = trimmedOptions;
        correctOptionId = trimmedCorrectId;
      } else {
        exerciseType = "guided_cloze";
        options = null;
        correctOptionId = null;
      }
    }

    let audioText: string | null = null;
    if (exerciseType === "listen_choice" || exerciseType === "listen_type") {
      const candidateAudio = raw.audioText?.trim() || sentenceEn;
      if (candidateAudio.length > MAX_TTS_TEXT_LENGTH) {
        if (exerciseType === "listen_choice") {
          exerciseType = "guided_cloze";
          options = null;
          correctOptionId = null;
        } else {
          exerciseType = "typing_cloze";
        }
        audioText = null;
      } else {
        audioText = candidateAudio;
      }
    }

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
      explanationVi: raw.explanationVi.trim() || planned.card.nuanceVi,
      options,
      correctOptionId,
      audioText,
      audioKey: null,
      audioUrl: null,
    };
  });
}
