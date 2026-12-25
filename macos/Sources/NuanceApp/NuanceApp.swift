import SwiftData
import SwiftUI

@main
struct NuanceApp: App {
    var body: some Scene {
        WindowGroup("Nuance") {
            MainContentView()
        }
        .modelContainer(for: [
            CardEntity.self,
            FsrsStateEntity.self,
            ReviewLogEntity.self
        ])
    }
}
