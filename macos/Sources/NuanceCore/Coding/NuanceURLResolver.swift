import Foundation

public enum NuanceURLResolver {
    /// Resolves an API path relative to `baseURL` without double percent-encoding
    /// pre-encoded path segments such as `/v1/audio/tts%2Fus%2Fabc.mp3`.
    public static func resolve(path: String, relativeTo baseURL: URL) -> URL? {
        if let absolute = URL(string: path), absolute.scheme != nil {
            return absolute
        }
        return URL(string: path, relativeTo: baseURL)?.absoluteURL
    }
}
