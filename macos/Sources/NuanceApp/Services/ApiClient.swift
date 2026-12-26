import Foundation
import NuanceCore

enum NuanceApiError: Error, LocalizedError, Sendable {
    case invalidURL
    case missingToken
    case httpError(statusCode: Int, message: String)
    case decodingFailed

    var errorDescription: String? {
        switch self {
        case .invalidURL:
            return "Invalid Nuance API base URL."
        case .missingToken:
            return "Add your Personal Bearer Token in Settings."
        case .httpError(let statusCode, let message):
            return "API error (\(statusCode)): \(message)"
        case .decodingFailed:
            return "The backend returned an unexpected payload."
        }
    }
}

actor NuanceApiClient {
    private var baseURL: URL
    private var bearerToken: String
    private let session: URLSession
    private let encoder: JSONEncoder
    private let decoder: JSONDecoder

    init(baseURL: URL, bearerToken: String, session: URLSession = .shared) {
        self.baseURL = baseURL
        self.bearerToken = bearerToken
        self.session = session
        self.encoder = NuanceJSONCoding.makeEncoder()
        self.decoder = NuanceJSONCoding.makeDecoder()
    }

    func update(baseURL: URL, bearerToken: String) {
        self.baseURL = baseURL
        self.bearerToken = bearerToken
    }

    func health() async throws -> HealthResponse {
        try await get(path: "/v1/health", authorized: false)
    }

    func lookup(query: String, preferredAccent: NuanceAccent = .us) async throws -> LookupResponse {
        try await post(
            path: "/v1/lookup",
            body: LookupRequest(query: query, preferredAccent: preferredAccent)
        )
    }

    func evaluateApply(_ request: ApplyEvaluateRequest) async throws -> ApplyEvaluateResponse {
        try await post(path: "/v1/apply/evaluate", body: request)
    }

    func fetchTts(text: String, accent: NuanceAccent = .us) async throws -> TtsResponse {
        try await post(path: "/v1/tts", body: TtsRequest(text: text, accent: accent))
    }

    func downloadAudio(audioUrl: String) async throws -> Data {
        let url = try resolve(audioUrl)
        var request = URLRequest(url: url)
        request.httpMethod = "GET"
        try attachAuth(&request)
        let (data, response) = try await session.data(for: request)
        try validate(response: response, data: data)
        return data
    }

    func sync(_ request: SyncRequest) async throws -> SyncResponse {
        try await post(path: "/v1/sync", body: request)
    }

    private func post<Body: Encodable & Sendable, Output: Decodable & Sendable>(
        path: String,
        body: Body
    ) async throws -> Output {
        let url = try resolve(path)
        var request = URLRequest(url: url)
        request.httpMethod = "POST"
        request.setValue("application/json", forHTTPHeaderField: "Content-Type")
        try attachAuth(&request)
        request.httpBody = try encoder.encode(body)

        let (data, response) = try await session.data(for: request)
        try validate(response: response, data: data)
        do {
            return try decoder.decode(Output.self, from: data)
        } catch {
            throw NuanceApiError.decodingFailed
        }
    }

    private func get<Output: Decodable & Sendable>(path: String, authorized: Bool) async throws -> Output {
        let url = try resolve(path)
        var request = URLRequest(url: url)
        request.httpMethod = "GET"
        if authorized {
            try attachAuth(&request)
        }
        let (data, response) = try await session.data(for: request)
        try validate(response: response, data: data)
        do {
            return try decoder.decode(Output.self, from: data)
        } catch {
            throw NuanceApiError.decodingFailed
        }
    }

    private func attachAuth(_ request: inout URLRequest) throws {
        let token = bearerToken.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !token.isEmpty else {
            throw NuanceApiError.missingToken
        }
        request.setValue("Bearer \(token)", forHTTPHeaderField: "Authorization")
    }

    private func resolve(_ path: String) throws -> URL {
        if let absolute = URL(string: path), absolute.scheme != nil {
            return absolute
        }
        guard var components = URLComponents(url: baseURL, resolvingAgainstBaseURL: false) else {
            throw NuanceApiError.invalidURL
        }
        if path.hasPrefix("/") {
            if let queryIndex = path.firstIndex(of: "?") {
                components.path = String(path[..<queryIndex])
                components.query = String(path[path.index(after: queryIndex)...])
            } else {
                components.path = path
            }
        } else if let relative = URL(string: path, relativeTo: baseURL) {
            return relative
        }
        guard let url = components.url else {
            throw NuanceApiError.invalidURL
        }
        return url
    }

    private func validate(response: URLResponse, data: Data) throws {
        guard let http = response as? HTTPURLResponse else {
            throw NuanceApiError.httpError(statusCode: -1, message: "No HTTP response.")
        }
        guard (200...299).contains(http.statusCode) else {
            if let body = try? decoder.decode(ApiErrorBody.self, from: data) {
                throw NuanceApiError.httpError(statusCode: http.statusCode, message: body.message)
            }
            let text = String(data: data, encoding: .utf8) ?? "Unknown error"
            throw NuanceApiError.httpError(statusCode: http.statusCode, message: text)
        }
    }
}
