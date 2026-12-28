import NuanceCore
import SwiftUI

/// Plays the accent from Settings. The other accent is in the context menu.
struct AudioPlayButton: View {
    let text: String
    var cardId: String?
    var tint: Color = WarmEditorialTheme.ink
    var accentOverride: NuanceAccent? = nil

    @Environment(AppSession.self) private var session

    var body: some View {
        let targetAccent = accentOverride ?? session.settings.preferredAccent
        let keys = NuanceAccent.allCases.map { AudioPlaybackStatus.key(text: text, accent: $0) }
        let isLoading = session.audioStatus.loadingKey.map(keys.contains) ?? false
        let isPlaying = session.audioStatus.playingKey.map(keys.contains) ?? false
        let isFailed = session.audioStatus.failedKey.map(keys.contains) ?? false

        Button { play(targetAccent) } label: {
            Group {
                if isLoading {
                    ProgressView().controlSize(.small)
                } else {
                    Image(systemName: isFailed ? "speaker.slash.fill" : "speaker.wave.2.fill")
                        .symbolEffect(.variableColor.iterative, isActive: isPlaying)
                }
            }
            .font(.system(size: 14, weight: .semibold))
            .foregroundStyle(isPlaying ? WarmEditorialTheme.onStrong : WarmEditorialTheme.ink)
            .frame(width: 40, height: 40)
            .background(isPlaying ? tint : WarmEditorialTheme.sunk, in: Circle())
            .contentShape(Circle())
        }
        .buttonStyle(PressableStyle())
        .disabled(isLoading)
        .help(isFailed ? (session.audioStatus.errorMessage ?? "Không phát được. Bấm để thử lại.") : "Nghe phát âm")
        .accessibilityLabel(isPlaying ? "Dừng phát âm" : "Nghe phát âm: \(text)")
        .contextMenu {
            Button("Nghe giọng Mỹ") { play(.us) }
            Button("Nghe giọng Anh") { play(.uk) }
        }
    }

    private func play(_ accent: NuanceAccent) {
        Task { await session.playAudio(text, accent: accent, cardId: cardId) }
    }
}
