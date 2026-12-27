import assert from "node:assert/strict";
import test from "node:test";
import { assignExerciseTypes, sanitizeLearnItems } from "./planner.ts";
import { LearnSessionResponseSchema, type LearnSessionCardInput } from "../types.ts";

function makeCard(
  id: string,
  stage: "passive" | "prompted" | "active",
  streak = 0,
): LearnSessionCardInput {
  return {
    cardId: id,
    term: "push back",
    partOfSpeech: "phrasal verb",
    register: "Công việc / Tự nhiên",
    registerLevel: 4,
    nuanceVi: "Dời lịch hoặc trì hoãn một việc sang thời điểm sau.",
    exampleEn: "We had to push back the launch.",
    cueVi: "Dời lịch họp sang tuần sau",
    masteryStage: stage,
    stageStreak: streak,
  };
}

test("assignExerciseTypes alternates passive exercises with audio enabled", () => {
  const cards = [
    makeCard("p1", "passive", 0),
    makeCard("p2", "passive", 0),
    makeCard("p3", "passive", 1),
  ];
  const planned = assignExerciseTypes(cards, true);
  assert.deepEqual(
    planned.map((p) => p.exerciseType),
    ["listen_choice", "guided_cloze", "guided_cloze"],
  );
});

test("assignExerciseTypes forces guided_cloze for passive when audio is muted", () => {
  const cards = [makeCard("p1", "passive", 0), makeCard("p2", "passive", 1)];
  const planned = assignExerciseTypes(cards, false);
  assert.deepEqual(
    planned.map((p) => p.exerciseType),
    ["guided_cloze", "guided_cloze"],
  );
});

test("assignExerciseTypes routes prompted streak=1 to contextual_apply and handles active", () => {
  const cards = [
    makeCard("pr0", "prompted", 0),
    makeCard("pr1", "prompted", 0),
    makeCard("pr2", "prompted", 1),
    makeCard("a0", "active", 0),
    makeCard("a1", "active", 1),
    makeCard("a2", "active", 2),
  ];
  const planned = assignExerciseTypes(cards, true);
  assert.deepEqual(
    planned.map((p) => p.exerciseType),
    [
      "typing_cloze",
      "listen_type",
      "contextual_apply",
      "contextual_apply",
      "contextual_apply",
      "listen_type",
    ],
  );
});

test("sanitizeLearnItems repairs missing blanks and downgrades invalid listen_choice", () => {
  const planned = assignExerciseTypes([makeCard("c1", "passive", 0)], true);
  const sanitized = sanitizeLearnItems(planned, [
    {
      cardId: "c1",
      exerciseType: "listen_choice",
      sentenceEn: "They pushed back the deadline until Friday.",
      blankedSentenceEn: "They pushed back the deadline until Friday.",
      sentenceVi: "Họ dời hạn chót sang thứ Sáu.",
      expectedAnswer: "pushed back",
      acceptedAnswers: [],
      contextPromptVi: "Báo team đã dời hạn chót",
      grammarHintVi: "Chia quá khứ đơn",
      explanationVi: "Dùng quá khứ đơn vì sự việc đã diễn ra.",
      options: [{ id: "a", labelVi: "dời lịch", nuanceNoteVi: "đúng" }],
      correctOptionId: "z",
      audioText: null,
    },
  ]);

  assert.equal(sanitized.length, 1);
  assert.equal(sanitized[0].exerciseType, "guided_cloze");
  assert.equal(sanitized[0].blankedSentenceEn, "They ______ the deadline until Friday.");
  assert.deepEqual(sanitized[0].acceptedAnswers, ["pushed back"]);
  assert.equal(sanitized[0].options, null);
  assert.equal(sanitized[0].audioText, null);
});

test("LearnSessionResponseSchema accepts valid sanitized payload", () => {
  const planned = assignExerciseTypes([makeCard("c1", "passive", 0)], true);
  const items = sanitizeLearnItems(planned, [
    {
      cardId: "c1",
      exerciseType: "listen_choice",
      sentenceEn: "Could we push back the demo to Thursday?",
      blankedSentenceEn: "Could we ______ the demo to Thursday?",
      sentenceVi: "Mình dời buổi demo sang thứ Năm được không?",
      expectedAnswer: "push back",
      acceptedAnswers: ["push back"],
      contextPromptVi: "Đề nghị dời lịch demo",
      grammarHintVi: "Động từ nguyên mẫu sau could",
      explanationVi: "Rất tự nhiên trong môi trường công việc.",
      options: [
        { id: "a", labelVi: "Hủy bỏ hoàn toàn", nuanceNoteVi: "Quá mạnh" },
        { id: "b", labelVi: "Dời lịch sang sau", nuanceNoteVi: "Đúng sắc thái" },
        { id: "c", labelVi: "Đẩy nhanh tiến độ", nuanceNoteVi: "Ngược nghĩa" },
        { id: "d", labelVi: "Tham dự cùng lúc", nuanceNoteVi: "Sai nghĩa" },
      ],
      correctOptionId: "b",
      audioText: "Could we push back the demo to Thursday?",
    },
  ]);

  const parsed = LearnSessionResponseSchema.parse({
    sessionId: "sess-1",
    accent: "us",
    items,
    createdAt: new Date().toISOString(),
  });
  assert.equal(parsed.items[0].correctOptionId, "b");
  assert.equal(parsed.items[0].audioText, "Could we push back the demo to Thursday?");
});
