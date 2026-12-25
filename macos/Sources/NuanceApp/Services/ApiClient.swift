import Foundation

enum NuanceApiError: Error, LocalizedError, Sendable {
    case invalidURL
    case httpError(statusCode: Int, message: String)

    var errorDescription: String? {
        switch self {
        case .invalidURL:
            return "Invalid Nuance API base URL."
        case .httpError(let statusCode, let message):
            return "API error (\(statusCode)): \(message)"
        }
    }
}

actor NuanceApiClient {
    private let baseURL: URL
    private let bearerToken: String
    private let session: URLSession
    private let encoder: JSONEncoder
    private let decoder: JSONDecoder

    init(baseURL: URL, bearerToken: String, session: URLSession = .shared) {
        self.baseURL = baseURL
        self.bearerToken = bearerToken
        self.session = session

        let encoder = JSONEncoder()
        encoder.dateEncodingStrategy = .iso8601
        self.encoder = encoder

        let decoder = JSONDecoder()
        decoder.dateDecodingStrategy = .iso8601
        self.decoder = decoder
    }

    private func post<Body: Encodable & Sendable, Output: Decodable & Sendable>(
        path: String,
        body: Body
    ) async throws -> Output {
        guard let url = URL(string: path, relativeTo: baseURL) else {
            throw NuanceApiError.invalidURL
        }
        var request = URLRequest(url: url)
        request.httpMethod = "POST"
        request.setValue("application/json", forHTTPHeaderField: "Content-Type")
        if !bearerToken.isEmpty {
            request.setValue("Bearer \(bearerToken)", forHTTPHeaderField: "Authorization")
        }
        request.httpBody = try encoder.encode(body)

        let (data, response) = try await session.data(for: request)
        guard let http = response as? HTTPURLResponse else {
            throw NuanceApiError.httpError(statusCode: -1, message: "No HTTP response.")
        }
        guard (200...299).contains(http.statusCode) else {
            let text = String(data: data, encoding: .utf8) ?? "Unknown error"
            throw NuanceApiError.httpError(statusCode: http.statusCode, message: text)
        }
        return try decoder.decode(Output.self, from: data)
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

    func sync(_ request: SyncRequest) async throws -> SyncResponse {
        try await post(path: "/v1/sync", body: request)
    }
}
