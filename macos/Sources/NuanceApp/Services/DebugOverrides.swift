import Foundation

/// Lets a debug build run against a test server and a throwaway database, so a test run
/// cannot touch the user's cards, token or hotkey. Release builds always get nil.
///
///     NUANCE_STORE=/tmp/nuance.store NUANCE_API=http://localhost:8787 NUANCE_TOKEN=test swift run NuanceApp
struct DebugOverrides {
    var storeURL: URL
    var baseURL: String?
    var token: String

    static let current: DebugOverrides? = {
        #if DEBUG
        let environment = ProcessInfo.processInfo.environment
        guard let store = environment["NUANCE_STORE"] else { return nil }
        return DebugOverrides(
            storeURL: URL(fileURLWithPath: store),
            baseURL: environment["NUANCE_API"],
            token: environment["NUANCE_TOKEN"] ?? ""
        )
        #else
        return nil
        #endif
    }()
}
