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
        if let iconURL = Bundle.module.url(forResource: "AppIcon", withExtension: "png"),
           let iconImage = NSImage(contentsOf: iconURL) {
            NSApp.applicationIconImage = iconImage
        }
    }

    func applicationWillTerminate(_ notification: Notification) {
        hotkeys.stop()
    }

    func attach(session: AppSession) {
        guard !isAttached else { return }
        isAttached = true

        self.session = session
        panel.session = session
        hotkeys.onHotkey = { [weak self] in
            self?.panel.toggle()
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
        session.onDismissFloatingPanel = { [weak self] in
            self?.panel.hide()
        }
        Task { await session.bootstrap() }
    }

    func applicationShouldTerminateAfterLastWindowClosed(_ sender: NSApplication) -> Bool {
        false
    }
}
