import AppKit
import SwiftUI

private final class NuanceFloatingPanel: NSPanel {
    override var canBecomeKey: Bool { true }

    override func cancelOperation(_ sender: Any?) {
        orderOut(nil)
    }
}

@MainActor
final class FloatingPanelController: NSObject, NSWindowDelegate {
    weak var session: AppSession?
    private var panel: NSPanel?

    func toggle() {
        if let panel, panel.isVisible {
            panel.orderOut(nil)
        } else {
            show()
        }
    }

    func show() {
        let panel = panel ?? makePanel()
        self.panel = panel
        place(panel)
        // The panel takes the keyboard without activating Nuance (`.nonactivatingPanel`).
        // Activating would also bring the main window to the front, over the app the user works in.
        panel.makeKeyAndOrderFront(nil)
        session?.floatingPanelActivationCount += 1
    }

    func hide() {
        panel?.orderOut(nil)
    }

    /// Upper part of the screen that has the mouse, so the text the user is writing stays visible.
    private func place(_ panel: NSPanel) {
        let mouse = NSEvent.mouseLocation
        guard let screen = NSScreen.screens.first(where: { $0.frame.contains(mouse) }) ?? NSScreen.main else { return }
        let area = screen.visibleFrame
        panel.setFrameOrigin(NSPoint(
            x: area.midX - panel.frame.width / 2,
            y: max(area.minY, area.maxY - area.height * 0.14 - panel.frame.height)
        ))
    }

    private func makePanel() -> NSPanel {
        let panel = NuanceFloatingPanel(
            contentRect: NSRect(origin: .zero, size: FloatingPanelView.size),
            styleMask: [.borderless, .nonactivatingPanel],
            backing: .buffered,
            defer: false
        )
        panel.title = "Tra nhanh Nuance"
        panel.isFloatingPanel = true
        panel.isReleasedWhenClosed = false
        panel.level = .floating
        panel.collectionBehavior = [.canJoinAllSpaces, .fullScreenAuxiliary]
        panel.isMovableByWindowBackground = true
        // The window is larger than the visible glass and fully transparent around it.
        // The view draws its own shape and shadow, so the glass can grow with the results.
        panel.isOpaque = false
        panel.backgroundColor = .clear
        panel.hasShadow = false
        panel.delegate = self
        panel.identifier = NSUserInterfaceItemIdentifier("nuance-floating")
        if let session {
            let root = FloatingPanelView()
                .environment(session)
                .modelContainer(session.container)
            panel.contentView = NSHostingView(rootView: root)
        }
        return panel
    }
}
