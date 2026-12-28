import assert from "node:assert/strict";
import test from "node:test";
import { assignExerciseTypes, sanitizeLearnItems } from "./planner.ts";
import { extractJsonObject } from "../ai/json.ts";
import {
  FrameExtractResponseSchema,
  LearnSessionAiPayloadSchema,
  LearnSessionResponseSchema,
  type LearnSessionCardInput,
} from "../types.ts";

function makeCard(
  id: string,
  stage: "passive" | "prompted" | "active",
  streak = 0,
  cardType: "vocab" | "frame" = "vocab",
): LearnSessionCardInput {
  return {
    cardId: id,
    term: cardType === "frame" ? "A ranked first at X%, followed by B (Y%) and C (Z%)." : "push back",
    cardType,
    partOfSpeech: cardType === "frame" ? "Task 1 · So sánh" : "phrasal verb",
    register: cardType === "frame" ? "Học thuật / Writing" : "Công việc / Tự nhiên",
    registerLevel: cardType === "frame" ? 5 : 4,
    nuanceVi:
      cardType === "frame"
        ? "Dùng dấu phẩy trước followed by để liệt kê thứ hạng nối tiếp."
        : "Dời lịch hoặc trì hoãn một việc sang thời điểm sau.",
    exampleEn:
      cardType === "frame"
        ? "Norway ranked first at 82%, followed by Sweden (54%) and Germany (30%)."
        : "We had to push back the launch.",
    cueVi: cardType === "frame" ? "Xếp hạng nối tiếp 3 đối tượng" : "Dời lịch họp sang tuần sau",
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

test("LearnSessionAiPayloadSchema accepts nulls and empty strings and sanitizeLearnItems cleans them", () => {
  const planned = assignExerciseTypes([makeCard("c1", "passive", 0)], true);
  const aiPayload = LearnSessionAiPayloadSchema.parse({
    items: [
      {
        cardId: "c1",
        exerciseType: "listen_choice",
        sentenceEn: "We had to push back the design review.",
        blankedSentenceEn: null,
        sentenceVi: "Chúng tôi phải dời buổi review thiết kế.",
        expectedAnswer: "push back",
        acceptedAnswers: ["", "  ", "push back"],
        contextPromptVi: null,
        grammarHintVi: null,
        explanationVi: null,
        options: [
          { id: "a", labelVi: "", nuanceNoteVi: null },
          { id: "b", labelVi: "Dời lịch", nuanceNoteVi: "ok" },
          { id: "c", labelVi: "Hủy bỏ", nuanceNoteVi: "sai" },
          { id: "d", labelVi: "Đẩy nhanh", nuanceNoteVi: "sai" },
        ],
        correctOptionId: "b",
        audioText: null,
      },
    ],
  });

  const sanitized = sanitizeLearnItems(planned, aiPayload.items);
  assert.equal(sanitized[0].exerciseType, "guided_cloze");
  assert.equal(sanitized[0].blankedSentenceEn, "We had to ______ the design review.");
  assert.deepEqual(sanitized[0].acceptedAnswers, ["push back"]);
  assert.equal(sanitized[0].grammarHintVi, "");
  assert.equal(sanitized[0].explanationVi, planned[0].card.nuanceVi);
  assert.equal(sanitized[0].options, null);
  assert.equal(sanitized[0].correctOptionId, null);
  assert.doesNotThrow(() =>
    LearnSessionResponseSchema.parse({
      sessionId: "sess-2",
      accent: "us",
      items: sanitized,
      createdAt: new Date().toISOString(),
    }),
  );
});

test("sanitizeLearnItems throws when AI omits a cardId instead of shifting items", () => {
  const planned = assignExerciseTypes(
    [makeCard("c1", "passive", 0), makeCard("c2", "passive", 0)],
    true,
  );
  assert.throws(
    () =>
      sanitizeLearnItems(planned, [
        {
          cardId: "c1",
          exerciseType: "listen_choice",
          sentenceEn: "Let's push back the sync.",
          blankedSentenceEn: "Let's ______ the sync.",
          sentenceVi: "Hãy dời buổi họp đồng bộ.",
          expectedAnswer: "push back",
          acceptedAnswers: ["push back"],
          contextPromptVi: "Đề nghị dời họp",
          grammarHintVi: "",
          explanationVi: "Tự nhiên trong công việc.",
          options: null,
          correctOptionId: null,
          audioText: null,
        },
      ]),
    /omitted learn item for cardId=c2/,
  );
});

test("sanitizeLearnItems never leaks sentenceEn when blank cannot be located and normalizes curly apostrophes", () => {
  const card = makeCard("c1", "prompted", 0);
  card.term = "can't make it";
  const planned = assignExerciseTypes([card], false);

  const normalized = sanitizeLearnItems(planned, [
    {
      cardId: "c1",
      exerciseType: "typing_cloze",
      sentenceEn: "Sorry, I can’t make it tonight.",
      blankedSentenceEn: "",
      sentenceVi: "Xin lỗi, tối nay tôi không tới được.",
      expectedAnswer: "can't make it",
      acceptedAnswers: [],
      contextPromptVi: "Từ chối lịch hẹn tối nay",
      grammarHintVi: "",
      explanationVi: "Cách từ chối lịch sự.",
      options: null,
      correctOptionId: null,
      audioText: null,
    },
  ]);
  assert.equal(normalized[0].blankedSentenceEn, "Sorry, I ______ tonight.");

  const missing = sanitizeLearnItems(planned, [
    {
      cardId: "c1",
      exerciseType: "typing_cloze",
      sentenceEn: "Sorry, I will miss dinner tonight.",
      blankedSentenceEn: "Sorry, I will miss dinner tonight.",
      sentenceVi: "Xin lỗi, tôi sẽ lỡ bữa tối nay.",
      expectedAnswer: "unavailable phrase",
      acceptedAnswers: [],
      contextPromptVi: "Từ chối lịch hẹn",
      grammarHintVi: "",
      explanationVi: "Cách từ chối lịch sự.",
      options: null,
      correctOptionId: null,
      audioText: null,
    },
  ]);
  assert.equal(missing[0].blankedSentenceEn, "______");
  assert.equal(missing[0].blankedSentenceEn.includes("dinner"), false);
});

test("sanitizeLearnItems downgrades listening exercises when audioText exceeds 300 chars", () => {
  const longSentence = `We decided to push back the launch because ${"the review team needed extra validation cycles ".repeat(7).trim()}.`;
  assert.ok(longSentence.length > 300);

  const planned = assignExerciseTypes(
    [makeCard("p1", "passive", 0), makeCard("pr0", "prompted", 0), makeCard("pr1", "prompted", 0)],
    true,
  );
  // Confirm planned types: p1=listen_choice, pr0=typing_cloze, pr1=listen_type
  assert.deepEqual(
    planned.map((p) => p.exerciseType),
    ["listen_choice", "typing_cloze", "listen_type"],
  );

  const validOptions = [
    { id: "a", labelVi: "Dời lịch", nuanceNoteVi: "Đúng" },
    { id: "b", labelVi: "Hủy bỏ", nuanceNoteVi: "Sai" },
    { id: "c", labelVi: "Đẩy nhanh", nuanceNoteVi: "Sai" },
    { id: "d", labelVi: "Giữ nguyên", nuanceNoteVi: "Sai" },
  ];

  const sanitized = sanitizeLearnItems(planned, [
    {
      cardId: "p1",
      exerciseType: "listen_choice",
      sentenceEn: longSentence,
      blankedSentenceEn: longSentence.replace("push back", "______"),
      sentenceVi: "Câu dài quá 300 ký tự.",
      expectedAnswer: "push back",
      acceptedAnswers: ["push back"],
      contextPromptVi: "Dời lịch ra mắt",
      grammarHintVi: "",
      explanationVi: "Giải thích ngắn.",
      options: validOptions,
      correctOptionId: "a",
      audioText: longSentence,
    },
    {
      cardId: "pr0",
      exerciseType: "typing_cloze",
      sentenceEn: "Short sentence to push back.",
      blankedSentenceEn: "Short sentence to ______.",
      sentenceVi: "Câu ngắn.",
      expectedAnswer: "push back",
      acceptedAnswers: ["push back"],
      contextPromptVi: "Dời lịch",
      grammarHintVi: "",
      explanationVi: "Giải thích ngắn.",
      options: null,
      correctOptionId: null,
      audioText: null,
    },
    {
      cardId: "pr1",
      exerciseType: "listen_type",
      sentenceEn: longSentence,
      blankedSentenceEn: longSentence.replace("push back", "______"),
      sentenceVi: "Câu dài quá 300 ký tự.",
      expectedAnswer: "push back",
      acceptedAnswers: ["push back"],
      contextPromptVi: "Dời lịch ra mắt",
      grammarHintVi: "",
      explanationVi: "Giải thích ngắn.",
      options: null,
      correctOptionId: null,
      audioText: longSentence,
    },
  ]);

  assert.equal(sanitized[0].exerciseType, "guided_cloze");
  assert.equal(sanitized[0].options, null);
  assert.equal(sanitized[0].correctOptionId, null);
  assert.equal(sanitized[0].audioText, null);

  assert.equal(sanitized[2].exerciseType, "typing_cloze");
  assert.equal(sanitized[2].audioText, null);
});

test("assignExerciseTypes routes frame cards through frame_cloze -> guided_frame_apply -> blind_frame_apply", () => {
  const cards = [
    makeCard("f1", "passive", 0, "frame"),
    makeCard("f2", "passive", 1, "frame"),
    makeCard("f3", "prompted", 0, "frame"),
    makeCard("f4", "prompted", 1, "frame"),
    makeCard("f5", "active", 0, "frame"),
  ];
  const planned = assignExerciseTypes(cards, true);
  assert.deepEqual(
    planned.map((p) => p.exerciseType),
    [
      "frame_cloze",
      "guided_frame_apply",
      "guided_frame_apply",
      "blind_frame_apply",
      "blind_frame_apply",
    ],
  );
});

test("sanitizeLearnItems keeps frame exercises non-listening and blanks only connector in frame_cloze", () => {
  const planned = assignExerciseTypes(
    [makeCard("f1", "passive", 0, "frame"), makeCard("f2", "active", 0, "frame")],
    true,
  );
  const sanitized = sanitizeLearnItems(planned, [
    {
      cardId: "f1",
      exerciseType: "frame_cloze",
      sentenceEn: "Solar ranked first at 45%, followed by wind (32%) and hydro (18%).",
      blankedSentenceEn: "",
      sentenceVi: "Năng lượng mặt trời đứng đầu với 45%, theo sau là gió (32%) và thủy điện (18%).",
      expectedAnswer: "followed by",
      acceptedAnswers: ["followed by"],
      contextPromptVi: "Xếp hạng nguồn điện: Mặt trời 45%, gió 32%, thủy điện 18%",
      grammarHintVi: "Mệnh đề phân từ quá khứ",
      explanationVi: "Dùng dấu phẩy trước followed by.",
      options: null,
      correctOptionId: null,
      audioText: "Solar ranked first at 45%, followed by wind (32%) and hydro (18%).",
    },
    {
      cardId: "f2",
      exerciseType: "blind_frame_apply",
      sentenceEn: "Tea ranked first at 60%, followed by coffee (25%) and juice (15%).",
      blankedSentenceEn: "",
      sentenceVi: "Trà đứng đầu với 60%, theo sau là cà phê (25%) và nước ép (15%).",
      expectedAnswer: "followed by",
      acceptedAnswers: ["followed by"],
      contextPromptVi: "Viết 1 câu xếp hạng nối tiếp: Trà 60%, cà phê 25%, nước ép 15%",
      grammarHintVi: "",
      explanationVi: "Khung xương sống xếp hạng nối tiếp.",
      options: null,
      correctOptionId: null,
      audioText: null,
    },
  ]);

  assert.equal(sanitized[0].exerciseType, "frame_cloze");
  assert.equal(
    sanitized[0].blankedSentenceEn,
    "Solar ranked first at 45%, ______ wind (32%) and hydro (18%).",
  );
  assert.equal(sanitized[0].audioText, null);
  assert.equal(sanitized[1].exerciseType, "blind_frame_apply");
  assert.equal(sanitized[1].audioText, null);
  assert.ok(sanitized[1].blankedSentenceEn.length > 0);
});

test("FrameExtractResponseSchema validates extracted writing frames", () => {
  const parsed = FrameExtractResponseSchema.parse({
    frames: [
      {
        frame: "A ranked first at X%, followed by B (Y%) and C (Z%).",
        functionVi: "Xếp hạng nối tiếp 3 đối tượng",
        category: "Task 1 · So sánh",
        register: "Học thuật / Writing",
        registerLevel: 5,
        nuanceVi: "Dùng dấu phẩy trước followed by.",
        exampleEn: "Norway ranked first at 82%, followed by Sweden (54%) and Germany (30%).",
        exampleVi: "Na Uy đứng đầu với 82%, theo sau là Thụy Điển (54%) và Đức (30%).",
        clozePrompt: "Norway ranked first at 82%, ______ Sweden (54%) and Germany (30%).",
        suggestedTags: ["Writing", "Task1", "Comparison"],
      },
    ],
  });
  assert.equal(parsed.frames.length, 1);
  assert.equal(parsed.frames[0].registerLevel, 5);
});

test("extractJsonObject parses valid, fenced, missing-comma, and trailing-comma JSON", () => {
  assert.deepEqual(extractJsonObject('{"items":[{"cardId":"1"}]}'), {
    items: [{ cardId: "1" }],
  });

  assert.deepEqual(extractJsonObject('```json\n{"items":[{"cardId":"2"}]}\n```'), {
    items: [{ cardId: "2" }],
  });

  // Missing comma between adjacent array objects (line/col `Expected ',' or ']'` error class)
  const missingComma = '{\n  "items": [\n    {"cardId": "1"}\n    {"cardId": "2"}\n  ]\n}';
  assert.deepEqual(extractJsonObject(missingComma), {
    items: [{ cardId: "1" }, { cardId: "2" }],
  });

  // Trailing commas before closing brackets
  const trailingComma = '{"items": [{"cardId": "1",},],}';
  assert.deepEqual(extractJsonObject(trailingComma), {
    items: [{ cardId: "1" }],
  });
});
