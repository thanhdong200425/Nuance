import AVFoundation
import Foundation
import NuanceCore

enum AudioPlaybackState: Equatable {
    case idle
    case loading
    case playing
    case failed(String)
}

@MainActor
final class AudioPlaybackService: NSObject, AVAudioPlayerDelegate {
    private(set) var state: AudioPlaybackState = .idle
    var onStateChange: ((AudioPlaybackState) -> Void)?

    private var player: AVAudioPlayer?
    private let cacheDirectory: URL

    override init() {
        let root = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask).first
            ?? FileManager.default.temporaryDirectory
        cacheDirectory = root.appendingPathComponent("Nuance/audio", isDirectory: true)
        super.init()
        try? FileManager.default.createDirectory(at: cacheDirectory, withIntermediateDirectories: true)
    }

    func play(text: String, accent: NuanceAccent, client: NuanceApiClient) async {
        let trimmed = text.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { return }
        setState(.loading)
        do {
            let tts = try await client.fetchTts(text: trimmed, accent: accent)
            let data = try await cachedAudio(for: tts, client: client)
            try play(data: data)
        } catch {
            setState(.failed(error.localizedDescription))
        }
    }

    func stop() {
        player?.stop()
        player = nil
        setState(.idle)
    }

    nonisolated func audioPlayerDidFinishPlaying(_ player: AVAudioPlayer, successfully flag: Bool) {
        Task { @MainActor in
            self.player = nil
            self.setState(.idle)
        }
    }

    private func cachedAudio(for tts: TtsResponse, client: NuanceApiClient) async throws -> Data {
        let fileURL = cacheFileURL(for: tts.audioKey)
        if FileManager.default.fileExists(atPath: fileURL.path) {
            return try Data(contentsOf: fileURL)
        }
        let data = try await client.downloadAudio(audioUrl: tts.audioUrl)
        try FileManager.default.createDirectory(at: fileURL.deletingLastPathComponent(), withIntermediateDirectories: true)
        try data.write(to: fileURL, options: .atomic)
        return data
    }

    private func cacheFileURL(for audioKey: String) -> URL {
        let safe = audioKey.replacingOccurrences(of: "/", with: "_")
        return cacheDirectory.appendingPathComponent(safe)
    }

    private func play(data: Data) throws {
        player?.stop()
        let player = try AVAudioPlayer(data: data)
        player.delegate = self
        player.prepareToPlay()
        player.play()
        self.player = player
        setState(.playing)
    }

    private func setState(_ state: AudioPlaybackState) {
        self.state = state
        onStateChange?(state)
    }
}
