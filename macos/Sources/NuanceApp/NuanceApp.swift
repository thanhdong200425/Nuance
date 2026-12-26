import SwiftData
import SwiftUI

@main
struct NuanceApp: App {
    @NSApplicationDelegateAdaptor(AppDelegate.self) private var appDelegate
    @State private var session = AppSession()

    var body: some Scene {
        WindowGroup("Nuance") {
            MainContentView()
                .environment(session)
                .background(WindowAccessor())
                .onAppear {
                    appDelegate.attach(session: session)
                }
        }
        .modelContainer(session.container)
        .defaultSize(width: 980, height: 680)

        Settings {
            SettingsView()
                .environment(session)
                .modelContainer(session.container)
                .frame(minWidth: 520, minHeight: 480)
        }
    }
}

private struct WindowAccessor: NSViewRepresentable {
    func makeNSView(context: Context) -> NSView {
        let view = NSView()
        DispatchQueue.main.async {
            view.window?.identifier = NSUserInterfaceItemIdentifier("nuance-main")
            view.window?.title = "Nuance"
        }
        return view
    }

    func updateNSView(_ nsView: NSView, context: Context) {}
}
