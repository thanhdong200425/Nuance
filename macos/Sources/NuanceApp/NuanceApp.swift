import SwiftData
import SwiftUI

@main
struct NuanceApp: App {
    @NSApplicationDelegateAdaptor(AppDelegate.self) private var appDelegate
    @State private var session = AppSession()

    var body: some Scene {
        Window("Nuance", id: "nuance-main") {
            MainContentView()
                .environment(session)
                .preferredColorScheme(session.settings.themeMode.colorScheme)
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
                .preferredColorScheme(session.settings.themeMode.colorScheme)
                .frame(minWidth: 540, minHeight: 540)
        }
    }
}

private struct WindowAccessor: NSViewRepresentable {
    func makeNSView(context: Context) -> NSView {
        let view = NSView()
        DispatchQueue.main.async {
            view.window?.identifier = NSUserInterfaceItemIdentifier("nuance-main")
            view.window?.title = "Nuance"
            view.window?.backgroundColor = WarmEditorialTheme.nsBackground
        }
        return view
    }

    func updateNSView(_ nsView: NSView, context: Context) {}
}
