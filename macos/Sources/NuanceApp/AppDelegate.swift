import AppKit
import NuanceCore
import SwiftUI

@MainActor
final class AppDelegate: NSObject, NSApplicationDelegate {
    let hotkeys = HotkeyService()
    let panel = FloatingPanelController()
    weak var session: AppSession?

    func applicationDidFinishLaunching(_ notification: Notification) {
        NSApp.setActivationPolicy(.regular)
    }

    func attach(session: AppSession) {
        self.session = session
        panel.session = session
        hotkeys.onHotkey = { [weak self] in
            self?.panel.toggle()
        }
        hotkeys.start(binding: session.settings.hotkey)
        session.onHotkeyChanged = { [weak self] binding in
            self?.hotkeys.update(binding: binding)
        }
        Task { await session.bootstrap() }
    }

    func updateHotkey(_ binding: HotkeyBinding) {
        hotkeys.update(binding: binding)
    }

    func applicationShouldTerminateAfterLastWindowClosed(_ sender: NSApplication) -> Bool {
        false
    }
}
