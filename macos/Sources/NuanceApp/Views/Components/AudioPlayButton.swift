import SwiftUI

struct AudioPlayButton: View {
    let text: String
    @Environment(AppSession.self) private var session

    var body: some View {
        Button {
            Task { await session.playAudio(text) }
        } label: {
            HStack(spacing: 6) {
                switch session.audioState {
                case .loading:
                    ProgressView()
                        .controlSize(.small)
                case .playing:
                    Image(systemName: "speaker.wave.2.fill")
                case .failed:
                    Image(systemName: "speaker.slash")
                case .idle:
                    Image(systemName: "speaker.wave.2")
                }
                Text(label)
                    .font(WarmEditorialTheme.bodyFont(size: 12, weight: .medium))
            }
            .foregroundStyle(WarmEditorialTheme.accent)
        }
        .buttonStyle(.plain)
        .help("Play pronunciation")
    }

    private var label: String {
        switch session.audioState {
        case .loading: return "Loading"
        case .playing: return "Playing"
        case .failed: return "Retry"
        case .idle: return "Listen"
        }
    }
}
