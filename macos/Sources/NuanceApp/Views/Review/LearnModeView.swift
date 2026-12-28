import NuanceCore
import SwiftUI

struct LearnModeView: View {
    @Environment(AppSession.self) private var session

    var body: some View {
        let learn = session.learnState
        switch learn.phase {
        case .idle:
            if session.reviewQueue.isEmpty {
                if session.reviewMode.isWritingTrack {
                    WritingEmptyCard()
                } else {
                    ReviewDoneView(hasReviewed: session.reviewedTodayCount > 0)
                }
            } else {
                LearnIdleCard()
            }
        case .loading:
            LearnLoadingCard()
        case .offlineFallback(let message):
            LearnOfflineFallbackCard(message: message)
        case .active:
            if let entry = learn.currentEntry {
                LearnActiveExerciseView(entry: entry, learn: learn)
                    .id("\(entry.id)-\(entry.effectiveType.rawValue)")
            } else if session.reviewMode.isWritingTrack {
                WritingEmptyCard()
            } else {
                ReviewDoneView(hasReviewed: session.reviewedTodayCount > 0)
            }
        case .summary:
            LearnSummaryView(learn: learn)
        }
    }
}

private struct WritingEmptyCard: View {
    @Environment(AppSession.self) private var session

    var body: some View {
        let hasFrames = session.writingTotalCardCount > 0
        VStack(spacing: 12) {
            Image(systemName: hasFrames ? "checkmark" : "square.and.pencil")
                .font(.system(size: 32, weight: .bold))
                .foregroundStyle(WarmEditorialTheme.onStrong)
                .frame(width: 78, height: 78)
                .background(
                    (hasFrames ? WarmEditorialTheme.saved : WarmEditorialTheme.levelColor(.formal))
                        .shadow(.inner(color: .black.opacity(0.16), radius: 0, y: -4)),
                    in: Circle()
                )
                .padding(.bottom, 6)
            Text(hasFrames ? "Xong khung Writing hôm nay" : "Chưa có khung câu Writing nào")
                .font(WarmEditorialTheme.bodyFont(size: 24, weight: .bold))
                .foregroundStyle(WarmEditorialTheme.ink)
            Text(hasFrames
                ? "Bạn đã có \(session.writingTotalCardCount) khung câu. Muốn luyện thêm ngay trước khi viết?"
                : "Dán 1 câu mẫu hay hoặc cả danh sách khung câu để AI tách và tạo bài luyện phản xạ Writing.")
                .font(WarmEditorialTheme.bodyFont(size: 15))
                .foregroundStyle(WarmEditorialTheme.muted)
                .multilineTextAlignment(.center)
                .fixedSize(horizontal: false, vertical: true)
                .frame(maxWidth: 420)
            HStack(spacing: 10) {
                Button("Thêm khung câu") {
                    session.isAddWritingSheetPresented = true
                }
                .buttonStyle(PillButtonStyle(fill: hasFrames ? nil : WarmEditorialTheme.ink))
                if hasFrames {
                    Button("Luyện thêm khung câu") {
                        session.startLearnSession(forceReload: true, practiceAllFrames: true)
                    }
                    .buttonStyle(PillButtonStyle(fill: WarmEditorialTheme.ink))
                }
            }
            .padding(.top, 6)
        }
        .padding(32)
        .frame(maxWidth: 560)
        .cardSurface(cornerRadius: 28)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
    }
}

private struct LearnIdleCard: View {
    @Environment(AppSession.self) private var session

    var body: some View {
        let isWriting = session.reviewMode.isWritingTrack
        VStack(spacing: 16) {
            VStack(spacing: 6) {
                Text(isWriting ? "Phiên Writing · Khung câu" : "Phiên Learn thích ứng")
                    .font(WarmEditorialTheme.bodyFont(size: 24, weight: .bold))
                    .foregroundStyle(WarmEditorialTheme.ink)
                Text(isWriting
                    ? "AI sẽ tạo đề số liệu / ý tưởng mới để bạn luyện \(max(1, session.nextLearnBatchCount)) khung câu xương sống."
                    : "AI sẽ soạn tối đa \(max(1, session.nextLearnBatchCount)) bài tập ngữ cảnh mới phù hợp bậc thành thạo của bạn.")
                    .font(WarmEditorialTheme.bodyFont(size: 15))
                    .foregroundStyle(WarmEditorialTheme.muted)
                    .multilineTextAlignment(.center)
                    .fixedSize(horizontal: false, vertical: true)
            }
            HStack(spacing: 10) {
                if !isWriting {
                    Button("Ôn Flashcard nhanh") {
                        session.setReviewMode(.flashcard)
                    }
                    .buttonStyle(PillButtonStyle(fill: nil))
                }
                Button(isWriting ? "Bắt đầu luyện Writing" : "Bắt đầu phiên Learn") {
                    session.startLearnSession(forceReload: true)
                }
                .buttonStyle(PillButtonStyle(fill: WarmEditorialTheme.ink))
            }
        }
        .padding(32)
        .frame(maxWidth: 560)
        .cardSurface(cornerRadius: 28)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
    }
}

private struct LearnLoadingCard: View {
    @Environment(AppSession.self) private var session

    var body: some View {
        let isWriting = session.reviewMode.isWritingTrack
        VStack(spacing: 14) {
            ProgressView()
                .controlSize(.regular)
            Text(isWriting ? "Đang tạo đề Writing mới…" : "Đang tạo phiên ngữ cảnh mới…")
                .font(WarmEditorialTheme.bodyFont(size: 19, weight: .semibold))
                .foregroundStyle(WarmEditorialTheme.ink)
            Text(isWriting
                ? "AI đang sinh số liệu và tình huống Writing bám sát khung câu của bạn."
                : "AI đang soạn tình huống tự nhiên và chuẩn bị audio nghe.")
                .font(WarmEditorialTheme.bodyFont(size: 14))
                .foregroundStyle(WarmEditorialTheme.muted)
                .multilineTextAlignment(.center)
            if !isWriting {
                Button("Ôn Flashcard nhanh") {
                    session.setReviewMode(.flashcard)
                }
                .buttonStyle(PillButtonStyle(fill: nil))
                .padding(.top, 4)
            }
        }
        .padding(32)
        .frame(maxWidth: 560)
        .cardSurface(cornerRadius: 28)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
    }
}

private struct LearnOfflineFallbackCard: View {
    let message: String
    @Environment(AppSession.self) private var session

    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            Text("Chưa mở được phiên Learn mới")
                .font(WarmEditorialTheme.bodyFont(size: 22, weight: .bold))
                .foregroundStyle(WarmEditorialTheme.ink)
            Text(message)
                .font(WarmEditorialTheme.bodyFont(size: 14.5))
                .foregroundStyle(WarmEditorialTheme.muted)
                .fixedSize(horizontal: false, vertical: true)
            HStack(spacing: 10) {
                Button("Thử lại Learn") {
                    session.startLearnSession(forceReload: true)
                }
                .buttonStyle(PillButtonStyle(fill: nil))
                Button("Ôn Flashcard cục bộ") {
                    session.setReviewMode(.flashcard)
                }
                .buttonStyle(PillButtonStyle(fill: WarmEditorialTheme.ink))
            }
            .padding(.top, 4)
        }
        .padding(30)
        .frame(maxWidth: 560, alignment: .leading)
        .cardSurface(cornerRadius: 28)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
    }
}

private struct LearnActiveExerciseView: View {
    let entry: LearnQueueEntry
    let learn: LearnSessionState

    @Environment(AppSession.self) private var session
    @FocusState private var isInputFocused: Bool

    private var outcome: LearnAnswerOutcome? { learn.outcome }
    private var displayStage: MasteryStage { outcome?.transition?.newStage ?? entry.masteryStage }
    private var displayStreak: Int { outcome?.transition?.newStreak ?? entry.stageStreak }
    private var levelColor: Color { WarmEditorialTheme.levelColor(RegisterLevel(level: entry.registerLevel)) }
    private var queueLabel: String {
        let total = max(1, learn.queue.count)
        let current = min(learn.currentIndex + 1, total)
        return "\(current) / \(total)"
    }

    var body: some View {
        ScrollView(.vertical) {
            VStack(alignment: .leading, spacing: 14) {
                statusRow
                exerciseCard
            }
            .frame(maxWidth: 620, alignment: .leading)
            .padding(.vertical, 24)
            .frame(maxWidth: .infinity)
        }
        .scrollBounceBehavior(.basedOnSize)
        .scrollClipDisabled()
        .safeAreaInset(edge: .bottom) {
            if let outcome {
                LearnOutcomeDock(outcome: outcome) {
                    session.advanceLearnCard()
                }
                .padding(.bottom, 6)
            }
        }
    }

    private var statusRow: some View {
        HStack {
            Text("Phiên Learn · Thẻ \(queueLabel)")
                .font(WarmEditorialTheme.bodyFont(size: 13.5, weight: .medium))
                .foregroundStyle(WarmEditorialTheme.muted)
            Spacer()
            HStack(spacing: 8) {
                if learn.audioMutedForSession {
                    Button {
                        session.unmuteAudioForLearnSession()
                    } label: {
                        HStack(spacing: 5) {
                            Image(systemName: "speaker.wave.2.fill")
                                .font(.system(size: 11, weight: .semibold))
                            Text("Bật lại loa")
                                .font(WarmEditorialTheme.bodyFont(size: 12, weight: .semibold))
                        }
                        .foregroundStyle(WarmEditorialTheme.levelColor(.work))
                        .padding(.horizontal, 10)
                        .padding(.vertical, 4)
                        .background(
                            WarmEditorialTheme.sunk,
                            in: Capsule()
                        )
                    }
                    .buttonStyle(PressableStyle())
                }
                if entry.isRetry {
                    Text("Làm lại")
                        .font(WarmEditorialTheme.bodyFont(size: 12, weight: .semibold))
                        .foregroundStyle(WarmEditorialTheme.accent)
                        .padding(.horizontal, 10)
                        .padding(.vertical, 4)
                        .background(
                            WarmEditorialTheme.accent.opacity(0.14),
                            in: RoundedRectangle(cornerRadius: 8, style: .continuous)
                        )
                }
            }
        }
    }

    private var exerciseCard: some View {
        VStack(alignment: .leading, spacing: 18) {
            HStack {
                MasteryStageBadge(stage: displayStage, streak: displayStreak)
                Spacer()
                Text(entry.effectiveType.badgeLabelVi)
                    .font(WarmEditorialTheme.bodyFont(size: 12, weight: .semibold))
                    .foregroundStyle(WarmEditorialTheme.muted)
                    .padding(.horizontal, 10)
                    .padding(.vertical, 4)
                    .background(
                        WarmEditorialTheme.sunk,
                        in: RoundedRectangle(cornerRadius: 8, style: .continuous)
                    )
            }

            switch entry.effectiveType {
            case .listenChoice:
                listenChoiceBody
            case .guidedCloze, .typingCloze, .listenType, .frameCloze:
                typingBody
            case .contextualApply:
                contextualApplyBody
            case .guidedFrameApply, .blindFrameApply:
                writingFrameApplyBody
            }

            if let commitError = learn.commitError {
                Text("Không lưu được kết quả ôn tập: \(commitError)")
                    .font(WarmEditorialTheme.bodyFont(size: 13.5, weight: .medium))
                    .foregroundStyle(WarmEditorialTheme.accent)
                    .padding(.horizontal, 12)
                    .padding(.vertical, 9)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .background(
                        WarmEditorialTheme.accent.opacity(0.12),
                        in: RoundedRectangle(cornerRadius: 10, style: .continuous)
                    )
                    .fixedSize(horizontal: false, vertical: true)
            }

            if let outcome {
                Divider()
                outcomeExplanation(outcome)
            }
        }
        .padding(28)
        .frame(maxWidth: .infinity, alignment: .leading)
        .cardSurface(cornerRadius: 28)
    }

    private var listenChoiceBody: some View {
        let audioText = entry.item.audioText ?? entry.item.sentenceEn
        let options = entry.item.options ?? []

        return VStack(alignment: .leading, spacing: 14) {
            Text("Nghe câu ngữ cảnh và chọn đúng sắc thái")
                .font(WarmEditorialTheme.bodyFont(size: 18, weight: .semibold))
                .foregroundStyle(WarmEditorialTheme.ink)

            LearnListenAudioRow(
                accent: learn.accent,
                audioText: audioText,
                audioUrl: entry.item.audioUrl,
                audioKey: entry.item.audioKey,
                showMuteButton: outcome == nil
            )

            VStack(spacing: 8) {
                ForEach(Array(options.enumerated()), id: \.element.id) { index, option in
                    ListenOptionButton(
                        option: option,
                        shortcutIndex: index + 1,
                        isSelected: outcome?.selectedOptionId == option.id,
                        isCorrect: option.id == entry.item.correctOptionId,
                        revealed: outcome != nil
                    ) {
                        session.selectListenOption(option.id)
                    }
                }
            }
        }
    }

    private var typingBody: some View {
        let isListenType = entry.effectiveType == .listenType
        let isGuided = entry.effectiveType == .guidedCloze
        let isFrameCloze = entry.effectiveType == .frameCloze
        let audioText = entry.item.audioText ?? entry.item.sentenceEn
        let extra = isGuided ? learn.hintsUsed : max(0, learn.hintsUsed - 1)
        let mask = TypingEvaluator.buildGuidedMask(
            expectedAnswer: entry.item.expectedAnswer,
            extraRevealedLetters: extra
        )
        let canRevealMoreHints = (!isGuided && learn.hintsUsed == 0) || (learn.hintsUsed < 4 && mask.contains("_"))
        let typedBinding = Binding(
            get: { session.learnState.typedAnswer },
            set: { session.updateLearnTypedAnswer($0) }
        )

        return VStack(alignment: .leading, spacing: 14) {
            if isFrameCloze && !entry.cueVi.isEmpty {
                Text(entry.cueVi.uppercased())
                    .font(WarmEditorialTheme.bodyFont(size: 11.5, weight: .bold))
                    .lineSpacing(3)
                    .foregroundStyle(levelColor)
            }
            Text(isListenType ? "Nghe câu và gõ lại đúng cụm từ còn thiếu" : entry.item.contextPromptVi)
                .font(WarmEditorialTheme.bodyFont(size: 18, weight: .semibold))
                .lineSpacing(6)
                .foregroundStyle(WarmEditorialTheme.ink)
                .fixedSize(horizontal: false, vertical: true)

            if isListenType {
                LearnListenAudioRow(
                    accent: learn.accent,
                    audioText: audioText,
                    audioUrl: entry.item.audioUrl,
                    audioKey: entry.item.audioKey,
                    showMuteButton: outcome == nil
                )
            }

            Text(entry.item.blankedSentenceEn)
                .font(WarmEditorialTheme.englishFont(size: 20, weight: .medium))
                .lineSpacing(6)
                .foregroundStyle(WarmEditorialTheme.ink)
                .padding(16)
                .frame(maxWidth: .infinity, alignment: .leading)
                .background(
                    WarmEditorialTheme.sunk,
                    in: RoundedRectangle(cornerRadius: 16, style: .continuous)
                )
                .fixedSize(horizontal: false, vertical: true)
                .textSelection(.enabled)

            if isGuided || learn.hintsUsed > 0 {
                HStack(spacing: 10) {
                    Text("GỢI Ý")
                        .font(WarmEditorialTheme.bodyFont(size: 11, weight: .bold))
                        .foregroundStyle(WarmEditorialTheme.muted)
                    Text(mask)
                        .font(.system(size: 16, weight: .semibold, design: .monospaced))
                        .foregroundStyle(WarmEditorialTheme.ink)
                }
                .padding(.horizontal, 12)
                .padding(.vertical, 8)
                .background(
                    WarmEditorialTheme.sunk.opacity(0.8),
                    in: RoundedRectangle(cornerRadius: 10, style: .continuous)
                )
            }

            if outcome == nil {
                TextField("Gõ đúng dạng từ trong câu…", text: typedBinding)
                    .textFieldStyle(.plain)
                    .font(WarmEditorialTheme.englishFont(size: 18, weight: .medium))
                    .focused($isInputFocused)
                    .padding(14)
                    .background(
                        WarmEditorialTheme.background,
                        in: RoundedRectangle(cornerRadius: 14, style: .continuous)
                    )
                    .overlay(
                        RoundedRectangle(cornerRadius: 14, style: .continuous)
                            .strokeBorder(
                                learn.grammarRetryPrompt != nil
                                    ? WarmEditorialTheme.accent
                                    : WarmEditorialTheme.border,
                                lineWidth: learn.grammarRetryPrompt != nil ? 1.5 : 1
                            )
                    )
                    .onSubmit { session.submitLearnTypedAnswer() }
                    .onAppear { isInputFocused = true }

                if let retryPrompt = learn.grammarRetryPrompt {
                    Text(retryPrompt)
                        .font(WarmEditorialTheme.bodyFont(size: 13.5, weight: .medium))
                        .foregroundStyle(WarmEditorialTheme.accent)
                        .padding(.horizontal, 12)
                        .padding(.vertical, 9)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .background(
                            WarmEditorialTheme.accent.opacity(0.12),
                            in: RoundedRectangle(cornerRadius: 10, style: .continuous)
                        )
                        .fixedSize(horizontal: false, vertical: true)
                }

                HStack(spacing: 10) {
                    Button("Gợi ý chữ") {
                        session.requestLearnHint()
                    }
                    .buttonStyle(PillButtonStyle(fill: nil))
                    .disabled(!canRevealMoreHints)

                    Button("Bỏ qua") {
                        session.giveUpLearnTypedAnswer()
                    }
                    .buttonStyle(.plain)
                    .font(WarmEditorialTheme.bodyFont(size: 14, weight: .medium))
                    .foregroundStyle(WarmEditorialTheme.muted)
                    .padding(.horizontal, 8)

                    Spacer()

                    Button("Kiểm tra") {
                        session.submitLearnTypedAnswer()
                    }
                    .buttonStyle(PillButtonStyle(fill: WarmEditorialTheme.ink))
                    .disabled(learn.typedAnswer.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
                }
            }
        }
    }

    private var contextualApplyBody: some View {
        let sentenceBinding = Binding(
            get: { session.learnState.applySentence },
            set: {
                session.learnState.applySentence = $0
                session.learnState.applyError = nil
            }
        )

        return VStack(alignment: .leading, spacing: 14) {
            HStack(alignment: .top, spacing: 12) {
                VStack(alignment: .leading, spacing: 4) {
                    Text(entry.term)
                        .font(WarmEditorialTheme.englishFont(size: 27, weight: .bold))
                        .foregroundStyle(levelColor)
                    Text("Tình huống: \(entry.item.contextPromptVi)")
                        .font(WarmEditorialTheme.bodyFont(size: 15))
                        .lineSpacing(4)
                        .foregroundStyle(WarmEditorialTheme.ink)
                        .fixedSize(horizontal: false, vertical: true)
                }
                Spacer(minLength: 0)
                AudioPlayButton(
                    text: entry.term,
                    cardId: entry.cardId,
                    tint: levelColor,
                    accentOverride: learn.accent
                )
            }

            if outcome == nil {
                TextField(
                    "Câu của bạn",
                    text: sentenceBinding,
                    prompt: Text("Viết câu tiếng Anh tự nhiên dùng “\(entry.term)”…"),
                    axis: .vertical
                )
                .textFieldStyle(.plain)
                .labelsHidden()
                .lineLimit(3...7)
                .font(WarmEditorialTheme.englishFont(size: 18, weight: .medium))
                .focused($isInputFocused)
                .padding(14)
                .background(
                    WarmEditorialTheme.sunk,
                    in: RoundedRectangle(cornerRadius: 16, style: .continuous)
                )
                .onAppear { isInputFocused = true }

                if let error = learn.applyError {
                    Text("Chưa chấm được câu này. \(error)")
                        .font(WarmEditorialTheme.bodyFont(size: 13.5))
                        .foregroundStyle(WarmEditorialTheme.accent)
                        .fixedSize(horizontal: false, vertical: true)
                }

                HStack {
                    Spacer()
                    Button {
                        Task { await session.evaluateLearnApply() }
                    } label: {
                        HStack(spacing: 8) {
                            if learn.isEvaluatingApply {
                                ProgressView().controlSize(.small)
                                Text("Đang chấm câu…")
                            } else {
                                Text("Chấm câu với AI")
                                KeyHint("⌘⏎")
                            }
                        }
                    }
                    .buttonStyle(PillButtonStyle(fill: levelColor))
                    .keyboardShortcut(.return, modifiers: .command)
                    .disabled(
                        learn.applySentence.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
                            || learn.isEvaluatingApply
                    )
                }
            } else if let feedback = outcome?.applyFeedback {
                ApplyFeedbackCard(feedback: feedback, color: levelColor)
            }
        }
    }

    private var writingFrameApplyBody: some View {
        let isBlind = entry.effectiveType == .blindFrameApply
        let showFrameSkeleton = !isBlind || learn.frameHintRevealed || outcome != nil
        let sentenceBinding = Binding(
            get: { session.learnState.applySentence },
            set: {
                session.learnState.applySentence = $0
                session.learnState.applyError = nil
            }
        )

        return VStack(alignment: .leading, spacing: 14) {
            VStack(alignment: .leading, spacing: 6) {
                HStack(spacing: 8) {
                    Text(isBlind ? "PHẢN XẠ PHÒNG THI · ẨN KHUNG" : "VIẾT THEO KHUNG GỢI Ý")
                        .font(WarmEditorialTheme.bodyFont(size: 11, weight: .bold))
                        .foregroundStyle(isBlind ? WarmEditorialTheme.accent : levelColor)
                    if !entry.partOfSpeech.isEmpty {
                        Text("· \(entry.partOfSpeech)")
                            .font(WarmEditorialTheme.bodyFont(size: 11.5, weight: .medium))
                            .foregroundStyle(WarmEditorialTheme.muted)
                    }
                }
                if !entry.cueVi.isEmpty {
                    Text("Mục tiêu: \(entry.cueVi)")
                        .font(WarmEditorialTheme.bodyFont(size: 14.5, weight: .semibold))
                        .lineSpacing(4)
                        .foregroundStyle(WarmEditorialTheme.muted)
                }
                Text(entry.item.contextPromptVi)
                    .font(WarmEditorialTheme.bodyFont(size: 17.5, weight: .semibold))
                    .lineSpacing(6)
                    .foregroundStyle(WarmEditorialTheme.ink)
                    .fixedSize(horizontal: false, vertical: true)
            }

            if showFrameSkeleton {
                VStack(alignment: .leading, spacing: 5) {
                    Text("KHUNG CÂU XƯƠNG SỐNG")
                        .font(WarmEditorialTheme.bodyFont(size: 10.5, weight: .bold))
                        .foregroundStyle(levelColor)
                    Text(entry.term)
                        .font(WarmEditorialTheme.englishFont(size: 17, weight: .semibold))
                        .lineSpacing(5)
                        .foregroundStyle(WarmEditorialTheme.ink)
                        .fixedSize(horizontal: false, vertical: true)
                    if !entry.nuanceVi.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
                        Text(entry.nuanceVi)
                            .font(WarmEditorialTheme.bodyFont(size: 13))
                            .lineSpacing(4)
                            .foregroundStyle(WarmEditorialTheme.muted)
                            .fixedSize(horizontal: false, vertical: true)
                    }
                }
                .padding(14)
                .frame(maxWidth: .infinity, alignment: .leading)
                .background(levelColor.opacity(0.08), in: RoundedRectangle(cornerRadius: 14, style: .continuous))
                .overlay(
                    RoundedRectangle(cornerRadius: 14, style: .continuous)
                        .strokeBorder(levelColor.opacity(0.28), lineWidth: 1)
                )
            } else {
                Button {
                    session.revealBlindFrameHint()
                } label: {
                    HStack(spacing: 6) {
                        Image(systemName: "eye")
                            .font(.system(size: 12.5, weight: .semibold))
                        Text("Hé lộ khung câu (giới hạn tối đa mức Khó)")
                            .font(WarmEditorialTheme.bodyFont(size: 13, weight: .semibold))
                    }
                    .foregroundStyle(WarmEditorialTheme.muted)
                    .padding(.horizontal, 12)
                    .padding(.vertical, 8)
                    .background(WarmEditorialTheme.sunk, in: RoundedRectangle(cornerRadius: 10, style: .continuous))
                }
                .buttonStyle(PressableStyle())
            }

            if outcome == nil {
                TextField(
                    "Câu Writing của bạn",
                    text: sentenceBinding,
                    prompt: Text("Viết 1 câu tiếng Anh học thuật hoàn chỉnh theo dữ liệu trên…"),
                    axis: .vertical
                )
                .textFieldStyle(.plain)
                .labelsHidden()
                .lineLimit(3...7)
                .font(WarmEditorialTheme.englishFont(size: 17.5, weight: .medium))
                .focused($isInputFocused)
                .padding(14)
                .background(
                    WarmEditorialTheme.sunk,
                    in: RoundedRectangle(cornerRadius: 16, style: .continuous)
                )
                .onAppear { isInputFocused = true }

                if let error = learn.applyError {
                    Text("Chưa chấm được câu này. \(error)")
                        .font(WarmEditorialTheme.bodyFont(size: 13.5))
                        .foregroundStyle(WarmEditorialTheme.accent)
                        .fixedSize(horizontal: false, vertical: true)
                }

                HStack {
                    Spacer()
                    Button {
                        Task { await session.evaluateLearnApply() }
                    } label: {
                        HStack(spacing: 8) {
                            if learn.isEvaluatingApply {
                                ProgressView().controlSize(.small)
                                Text("Đang chấm câu…")
                            } else {
                                Text("Chấm Writing với AI")
                                KeyHint("⌘⏎")
                            }
                        }
                    }
                    .buttonStyle(PillButtonStyle(fill: levelColor))
                    .keyboardShortcut(.return, modifiers: .command)
                    .disabled(
                        learn.applySentence.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
                            || learn.isEvaluatingApply
                    )
                }
            } else if let feedback = outcome?.applyFeedback {
                ApplyFeedbackCard(feedback: feedback, color: levelColor)
            }
        }
    }

    @ViewBuilder
    private func outcomeExplanation(_ outcome: LearnAnswerOutcome) -> some View {
        VStack(alignment: .leading, spacing: 10) {
            if let transition = outcome.transition, transition.promoted {
                HStack(spacing: 8) {
                    Image(systemName: "sparkles")
                        .font(.system(size: 14, weight: .semibold))
                        .foregroundStyle(WarmEditorialTheme.saved)
                    Text("Thăng bậc lên \(transition.newStage.labelVi)!")
                        .font(WarmEditorialTheme.bodyFont(size: 14.5, weight: .semibold))
                        .foregroundStyle(WarmEditorialTheme.saved)
                }
                .padding(.horizontal, 12)
                .padding(.vertical, 8)
                .frame(maxWidth: .infinity, alignment: .leading)
                .background(
                    WarmEditorialTheme.saved.opacity(0.14),
                    in: RoundedRectangle(cornerRadius: 12, style: .continuous)
                )
            }

            if !entry.effectiveType.isApply {
                VStack(alignment: .leading, spacing: 5) {
                    Text(outcome.isCorrect ? "Chính xác · \(entry.term)" : "Đáp án: \(entry.item.expectedAnswer)")
                        .font(WarmEditorialTheme.bodyFont(size: 16, weight: .bold))
                        .foregroundStyle(outcome.isCorrect ? WarmEditorialTheme.saved : WarmEditorialTheme.accent)
                    Text("“\(entry.item.sentenceEn)”")
                        .font(WarmEditorialTheme.englishFont(size: 16.5, weight: .medium))
                        .italic()
                        .lineSpacing(4)
                        .foregroundStyle(WarmEditorialTheme.ink)
                        .fixedSize(horizontal: false, vertical: true)
                    Text(entry.item.sentenceVi)
                        .font(WarmEditorialTheme.bodyFont(size: 14))
                        .lineSpacing(4)
                        .foregroundStyle(WarmEditorialTheme.muted)
                        .fixedSize(horizontal: false, vertical: true)
                    if !entry.item.explanationVi.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
                        Text(entry.item.explanationVi)
                            .font(WarmEditorialTheme.bodyFont(size: 14))
                            .lineSpacing(4)
                            .foregroundStyle(WarmEditorialTheme.ink)
                            .fixedSize(horizontal: false, vertical: true)
                            .padding(.top, 2)
                    }
                }
            }
        }
        .textSelection(.enabled)
    }
}

private struct LearnListenAudioRow: View {
    let accent: NuanceAccent
    let audioText: String
    let audioUrl: String?
    let audioKey: String?
    let showMuteButton: Bool

    @Environment(AppSession.self) private var session

    var body: some View {
        let key = AudioPlaybackStatus.key(text: audioText, accent: accent)
        let isLoading = session.audioStatus.loadingKey == key
        let isPlaying = session.audioStatus.playingKey == key
        let isFailed = session.audioStatus.failedKey == key
        let errorMessage = isFailed ? session.audioStatus.errorMessage : nil
        let accentLabel = accent.rawValue.uppercased()
        let buttonTitle = isPlaying
            ? "Đang phát (\(accentLabel))"
            : (isFailed ? "Thử nghe lại (\(accentLabel))" : "Nghe câu (\(accentLabel))")

        VStack(alignment: .leading, spacing: 6) {
            HStack(spacing: 10) {
                Button {
                    Task {
                        await session.playLearnAudio(
                            text: audioText,
                            audioUrl: audioUrl,
                            audioKey: audioKey
                        )
                    }
                } label: {
                    HStack(spacing: 8) {
                        if isLoading {
                            ProgressView().controlSize(.small)
                        } else {
                            Image(systemName: isPlaying ? "waveform" : (isFailed ? "speaker.slash.fill" : "speaker.wave.2.fill"))
                                .symbolEffect(.variableColor.iterative, isActive: isPlaying)
                        }
                        Text(buttonTitle)
                            .font(WarmEditorialTheme.bodyFont(size: 14, weight: .semibold))
                    }
                    .foregroundStyle(isPlaying ? WarmEditorialTheme.onStrong : WarmEditorialTheme.ink)
                    .padding(.horizontal, 16)
                    .frame(height: 40)
                    .background(
                        isPlaying ? WarmEditorialTheme.saved : WarmEditorialTheme.sunk,
                        in: Capsule()
                    )
                }
                .buttonStyle(PressableStyle())
                .disabled(isLoading)
                .help(errorMessage ?? "Nghe câu")

                Spacer()

                if showMuteButton {
                    Button("Đang không bật loa") {
                        session.muteAudioForLearnSession()
                    }
                    .buttonStyle(.plain)
                    .font(WarmEditorialTheme.bodyFont(size: 13, weight: .medium))
                    .foregroundStyle(WarmEditorialTheme.muted)
                }
            }

            if isFailed {
                let detail = errorMessage?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
                let detailSuffix = detail.isEmpty ? "." : ": \(detail.hasSuffix(".") ? detail : "\(detail).")"
                Text("Không phát được audio\(detailSuffix) Bấm để thử lại hoặc chọn \"Đang không bật loa\".")
                    .font(WarmEditorialTheme.bodyFont(size: 12.5))
                    .foregroundStyle(WarmEditorialTheme.accent)
                    .fixedSize(horizontal: false, vertical: true)
            }
        }
    }
}

private struct ListenOptionButton: View {
    let option: LearnExerciseOption
    let shortcutIndex: Int
    let isSelected: Bool
    let isCorrect: Bool
    let revealed: Bool
    var action: () -> Void

    @State private var isHovered = false

    private var fillColor: Color {
        if revealed && isCorrect { return WarmEditorialTheme.saved.opacity(0.14) }
        if revealed && isSelected && !isCorrect { return WarmEditorialTheme.accent.opacity(0.14) }
        if !revealed && isHovered { return WarmEditorialTheme.ink.opacity(0.05) }
        return WarmEditorialTheme.background
    }

    private var borderColor: Color {
        if revealed && isCorrect { return WarmEditorialTheme.saved }
        if revealed && isSelected && !isCorrect { return WarmEditorialTheme.accent }
        return WarmEditorialTheme.border
    }

    private var textColor: Color {
        if revealed && isCorrect { return WarmEditorialTheme.saved }
        if revealed && isSelected && !isCorrect { return WarmEditorialTheme.accent }
        return WarmEditorialTheme.ink
    }

    var body: some View {
        Button(action: action) {
            VStack(alignment: .leading, spacing: 4) {
                HStack(spacing: 10) {
                    Text(option.id.uppercased())
                        .font(WarmEditorialTheme.bodyFont(size: 12, weight: .bold))
                        .foregroundStyle(textColor)
                        .frame(width: 24, height: 24)
                        .background(borderColor.opacity(revealed && (isCorrect || isSelected) ? 0.18 : 0.12), in: Circle())
                    Text(option.labelVi)
                        .font(WarmEditorialTheme.bodyFont(size: 15, weight: revealed && isCorrect ? .semibold : .regular))
                        .foregroundStyle(textColor)
                        .fixedSize(horizontal: false, vertical: true)
                    Spacer(minLength: 0)
                    if !revealed && (1...4).contains(shortcutIndex) {
                        KeyHint("\(shortcutIndex)")
                    }
                }
                if revealed && !option.nuanceNoteVi.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
                    Text(option.nuanceNoteVi)
                        .font(WarmEditorialTheme.bodyFont(size: 13))
                        .foregroundStyle(WarmEditorialTheme.muted)
                        .padding(.leading, 34)
                        .fixedSize(horizontal: false, vertical: true)
                }
            }
            .padding(.horizontal, 14)
            .padding(.vertical, 11)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(fillColor, in: RoundedRectangle(cornerRadius: 14, style: .continuous))
            .overlay(
                RoundedRectangle(cornerRadius: 14, style: .continuous)
                    .strokeBorder(borderColor, lineWidth: revealed && (isCorrect || isSelected) ? 1.5 : 1)
            )
            .contentShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
        }
        .buttonStyle(PressableStyle())
        .disabled(revealed)
        .onHover { isHovered = $0 }
        .modifier(OptionShortcutModifier(index: shortcutIndex, enabled: !revealed))
    }
}

private struct OptionShortcutModifier: ViewModifier {
    let index: Int
    let enabled: Bool

    @ViewBuilder
    func body(content: Content) -> some View {
        if enabled && (1...4).contains(index) {
            content.keyboardShortcut(KeyEquivalent(Character("\(index)")), modifiers: [])
        } else {
            content
        }
    }
}

private struct LearnOutcomeDock: View {
    let outcome: LearnAnswerOutcome
    var onContinue: () -> Void

    private var gradeColor: Color {
        switch outcome.rating {
        case .again: return WarmEditorialTheme.accent
        case .hard: return WarmEditorialTheme.levelColor(.casual)
        case .good: return WarmEditorialTheme.saved
        case .easy: return WarmEditorialTheme.ink
        }
    }

    var body: some View {
        HStack(spacing: 14) {
            if outcome.isRetry {
                Text(outcome.isCorrect ? "Đã sửa đúng · giữ nguyên FSRS lượt đầu" : "Chưa đúng · thẻ sẽ quay lại cuối phiên")
                    .font(WarmEditorialTheme.bodyFont(size: 13.5))
                    .foregroundStyle(WarmEditorialTheme.muted)
                    .padding(.leading, 12)
            } else {
                HStack(spacing: 6) {
                    Text("Tự chấm:")
                        .foregroundStyle(WarmEditorialTheme.muted)
                    Text(outcome.rating.labelVi)
                        .fontWeight(.semibold)
                        .foregroundStyle(gradeColor)
                    if outcome.usedFramePeek {
                        Text("(có xem khung)")
                            .foregroundStyle(WarmEditorialTheme.muted)
                    }
                    Text("· hẹn lại \(outcome.nextIntervalLabel)")
                        .foregroundStyle(WarmEditorialTheme.muted)
                }
                .font(WarmEditorialTheme.bodyFont(size: 13.5))
                .padding(.leading, 12)
            }

            Button(action: onContinue) {
                HStack(spacing: 8) {
                    Text("Tiếp tục")
                    KeyHint("⏎")
                }
            }
            .buttonStyle(PillButtonStyle(fill: WarmEditorialTheme.ink))
            .keyboardShortcut(.return, modifiers: [])
        }
        .padding(7)
        .glassSurface(in: Capsule())
    }
}

private struct LearnSummaryView: View {
    let learn: LearnSessionState
    @Environment(AppSession.self) private var session

    var body: some View {
        let total = max(1, learn.totalInitialCards)
        VStack(spacing: 14) {
            Image(systemName: "checkmark")
                .font(.system(size: 34, weight: .bold))
                .foregroundStyle(WarmEditorialTheme.onStrong)
                .frame(width: 82, height: 82)
                .background(
                    WarmEditorialTheme.saved.shadow(.inner(color: .black.opacity(0.16), radius: 0, y: -4)),
                    in: Circle()
                )
            Text("Xong phiên Learn!")
                .font(WarmEditorialTheme.bodyFont(size: 26, weight: .bold))
                .foregroundStyle(WarmEditorialTheme.ink)
            Text("Đúng ngay lần đầu: \(learn.firstTryCorrectCount) / \(total) thẻ")
                .font(WarmEditorialTheme.bodyFont(size: 16))
                .foregroundStyle(WarmEditorialTheme.muted)

            if !learn.promotedWords.isEmpty {
                VStack(alignment: .leading, spacing: 8) {
                    Text("VỪA THĂNG BẬC")
                        .font(WarmEditorialTheme.bodyFont(size: 11, weight: .bold))
                        .foregroundStyle(WarmEditorialTheme.saved)
                    ForEach(learn.promotedWords) { word in
                        HStack {
                            Text(word.term)
                                .font(WarmEditorialTheme.englishFont(size: 16, weight: .semibold))
                                .foregroundStyle(WarmEditorialTheme.ink)
                            Spacer()
                            MasteryStageBadge(stage: word.newStage, streak: 0, showStreakDots: false)
                        }
                    }
                }
                .padding(16)
                .frame(maxWidth: 420, alignment: .leading)
                .background(
                    WarmEditorialTheme.background,
                    in: RoundedRectangle(cornerRadius: 16, style: .continuous)
                )
                .overlay(
                    RoundedRectangle(cornerRadius: 16, style: .continuous)
                        .strokeBorder(WarmEditorialTheme.border)
                )
            }

            if session.nextLearnBatchCount > 0 {
                Button("Học tiếp \(session.nextLearnBatchCount) thẻ nữa") {
                    session.startLearnSession(forceReload: true)
                }
                .buttonStyle(PillButtonStyle(fill: WarmEditorialTheme.ink))
                .padding(.top, 6)
            } else if session.reviewMode.isWritingTrack {
                HStack(spacing: 10) {
                    Button("Thêm khung câu") {
                        session.isAddWritingSheetPresented = true
                    }
                    .buttonStyle(PillButtonStyle(fill: nil))
                    Button("Luyện thêm khung câu") {
                        session.startLearnSession(forceReload: true, practiceAllFrames: true)
                    }
                    .buttonStyle(PillButtonStyle(fill: WarmEditorialTheme.ink))
                }
                .padding(.top, 6)
            } else {
                Button("Tra từ mới") {
                    session.selectedTab = .lookup
                }
                .buttonStyle(PillButtonStyle(fill: WarmEditorialTheme.ink))
                .padding(.top, 6)
            }
        }
        .padding(32)
        .frame(maxWidth: 560)
        .cardSurface(cornerRadius: 28)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
    }
}
