import NuanceCore
import SwiftUI

struct AudioPlayButton: View {
    let text: String
    var accent: NuanceAccent? = nil
    var cardId: String? = nil

    @Environment(AppSession.self) private var session

    var body: some View {
        let resolvedAccent = accent ?? session.settings.preferredAccent
        let key = AudioPlaybackStatus.key(text: text, accent: resolvedAccent)
        let isLoading = session.audioStatus.loadingKey == key
        let isPlaying = session.audioStatus.playingKey == key
        let isFailed = session.audioStatus.failedKey == key
        let accentLabel = resolvedAccent.rawValue.uppercased()

        Button {
            Task { await session.playAudio(text, accent: resolvedAccent, cardId: cardId) }
        } label: {
            HStack(spacing: 5) {
                if isLoading {
                    ProgressView()
                        .controlSize(.mini)
                } else if isPlaying {
                    Image(systemName: "waveform")
                } else if isFailed {
                    Image(systemName: "speaker.slash")
                } else {
                    Image(systemName: "speaker.wave.2")
                }
                Text(accentLabel)
                    .font(WarmEditorialTheme.bodyFont(size: 11, weight: .semibold))
            }
            .foregroundStyle(isPlaying ? WarmEditorialTheme.accent : WarmEditorialTheme.ink)
            .padding(.horizontal, 9)
            .padding(.vertical, 5)
            .background(isPlaying ? WarmEditorialTheme.accent.opacity(0.14) : WarmEditorialTheme.surfaceSecondary)
            .clipShape(Capsule())
        }
        .buttonStyle(.plain)
        .disabled(isLoading)
        .help(isPlaying ? "Dừng phát âm \(accentLabel)" : "Nghe phát âm \(accentLabel)")
    }
}
