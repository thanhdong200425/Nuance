import AVFoundation
import CryptoKit
import Foundation
import NuanceCore

struct AudioPlaybackStatus: Equatable, Sendable {
    var loadingKey: String?
    var playingKey: String?
    var failedKey: String?
    var errorMessage: String?

    static let idle = AudioPlaybackStatus()

    static func key(text: String, accent: NuanceAccent) -> String {
        "\(accent.rawValue)::\(text.trimmingCharacters(in: .whitespacesAndNewlines).lowercased())"
    }
}

@MainActor
final class AudioPlaybackService: NSObject, AVAudioPlayerDelegate {
    private(set) var status: AudioPlaybackStatus = .idle
    var onStatusChange: ((AudioPlaybackStatus) -> Void)?

    private var player: AVAudioPlayer?
    private var playbackGeneration = 0
    private var inFlightDownloads: [String: Task<Data, Error>] = [:]
    private let cacheDirectory: URL

    override init() {
        let root = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask).first
            ?? FileManager.default.temporaryDirectory
        cacheDirectory = root.appendingPathComponent("Nuance/audio", isDirectory: true)
        super.init()
        try? FileManager.default.createDirectory(at: cacheDirectory, withIntermediateDirectories: true)
    }

    @discardableResult
    func play(
        text: String,
        accent: NuanceAccent,
        client: NuanceApiClient,
        audioUrl: String? = nil,
        audioKey: String? = nil
    ) async -> String? {
        let trimmed = text.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { return nil }
        let key = AudioPlaybackStatus.key(text: trimmed, accent: accent)

        if status.playingKey == key {
            stop()
            return nil
        }

        playbackGeneration += 1
        let generation = playbackGeneration
        player?.stop()
        player = nil
        setStatus(AudioPlaybackStatus(loadingKey: key))

        do {
            let resolvedKey: String
            let resolvedURL: String
            let usedDirectURL: Bool
            if let audioUrl, !audioUrl.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
                resolvedKey = Self.resolvedCacheKey(text: trimmed, accent: accent, audioKey: audioKey)
                resolvedURL = audioUrl
                usedDirectURL = true
            } else {
                let tts = try await client.fetchTts(text: trimmed, accent: accent)
                guard generation == playbackGeneration else { return nil }
                resolvedKey = tts.audioKey
                resolvedURL = tts.audioUrl
                usedDirectURL = false
            }

            let data = try await fetchAndCache(cacheKey: resolvedKey, audioUrl: resolvedURL, client: client)
            guard generation == playbackGeneration else { return nil }
            try play(data: data, key: key)
            return usedDirectURL ? audioKey : resolvedKey
        } catch {
            if generation == playbackGeneration {
                setStatus(AudioPlaybackStatus(failedKey: key, errorMessage: error.localizedDescription))
            }
            return nil
        }
    }

    /// Best-effort prefetch of a pre-warmed audio file into local cache without starting playback.
    func prefetch(
        text: String,
        accent: NuanceAccent,
        audioUrl: String,
        audioKey: String?,
        client: NuanceApiClient
    ) async {
        let trimmed = text.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty, !audioUrl.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty else { return }
        let cacheKey = Self.resolvedCacheKey(text: trimmed, accent: accent, audioKey: audioKey)
        _ = try? await fetchAndCache(cacheKey: cacheKey, audioUrl: audioUrl, client: client)
    }

    func stop() {
        playbackGeneration += 1
        player?.stop()
        player = nil
        setStatus(.idle)
    }

    nonisolated func audioPlayerDidFinishPlaying(_ player: AVAudioPlayer, successfully flag: Bool) {
        let finishedID = ObjectIdentifier(player)
        Task { @MainActor in
            guard let current = self.player, ObjectIdentifier(current) == finishedID else { return }
            self.player = nil
            self.setStatus(.idle)
        }
    }

    private func fetchAndCache(cacheKey: String, audioUrl: String, client: NuanceApiClient) async throws -> Data {
        let fileURL = cacheFileURL(for: cacheKey)
        if FileManager.default.fileExists(atPath: fileURL.path),
           let existing = try? Data(contentsOf: fileURL),
           !existing.isEmpty {
            return existing
        }
        if let existingTask = inFlightDownloads[cacheKey] {
            return try await existingTask.value
        }

        let task = Task<Data, Error> {
            let data = try await client.downloadAudio(audioUrl: audioUrl)
            try FileManager.default.createDirectory(at: fileURL.deletingLastPathComponent(), withIntermediateDirectories: true)
            try data.write(to: fileURL, options: .atomic)
            return data
        }
        inFlightDownloads[cacheKey] = task
        defer { inFlightDownloads[cacheKey] = nil }
        return try await task.value
    }

    private static func resolvedCacheKey(text: String, accent: NuanceAccent, audioKey: String?) -> String {
        if let audioKey, !audioKey.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
            return audioKey
        }
        let seed = "\(accent.rawValue)|\(text.lowercased())"
        let digest = SHA256.hash(data: Data(seed.utf8))
        let hex = digest.map { String(format: "%02x", $0) }.joined()
        return "learn_\(accent.rawValue)_\(hex).mp3"
    }

    private func cacheFileURL(for audioKey: String) -> URL {
        let safe = audioKey.replacingOccurrences(of: "/", with: "_")
        return cacheDirectory.appendingPathComponent(safe)
    }

    private func play(data: Data, key: String) throws {
        player?.stop()
        let newPlayer = try AVAudioPlayer(data: data)
        newPlayer.delegate = self
        newPlayer.prepareToPlay()
        newPlayer.play()
        self.player = newPlayer
        setStatus(AudioPlaybackStatus(playingKey: key))
    }

    private func setStatus(_ newStatus: AudioPlaybackStatus) {
        self.status = newStatus
        onStatusChange?(newStatus)
    }
}
