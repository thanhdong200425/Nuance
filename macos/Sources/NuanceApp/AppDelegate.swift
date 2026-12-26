import AppKit
import NuanceCore
import SwiftUI

@MainActor
final class AppDelegate: NSObject, NSApplicationDelegate {
    let hotkeys = HotkeyService()
    let panel = FloatingPanelController()
    weak var session: AppSession?
    private var isAttached = false

    func applicationDidFinishLaunching(_ notification: Notification) {
        NSApp.setActivationPolicy(.regular)
    }

    func applicationWillTerminate(_ notification: Notification) {
        hotkeys.stop()
    }

    func attach(session: AppSession) {
        guard !isAttached else { return }
        isAttached = true

        self.session = session
        panel.session = session
        session.onDismissFloatingPanel = { [weak self] in
            self?.panel.hide()
        }
        hotkeys.onHotkey = { [weak self] in
            self?.panel.toggle()
        }
        guard DebugOverrides.current == nil else {
            // The installed app may own the hotkey. A test run opens the panel from the menu.
            Task { await session.bootstrap() }
            return
        }
        let initialOk = hotkeys.start(binding: session.settings.hotkey)
        session.hotkeyError = initialOk
            ? nil
            : "Không thể đăng ký phím tắt \(session.settings.hotkey.display) (có thể đang trùng với ứng dụng khác)."

        session.onHotkeyChanged = { [weak self] binding in
            guard let self else { return }
            let ok = self.hotkeys.update(binding: binding)
            self.session?.hotkeyError = ok
                ? nil
                : "Không thể đăng ký phím tắt \(binding.display) (có thể đang trùng với ứng dụng khác)."
        }
        Task { await session.bootstrap() }
    }

    func applicationShouldTerminateAfterLastWindowClosed(_ sender: NSApplication) -> Bool {
        false
    }
}
