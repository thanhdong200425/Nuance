import AppKit
import NuanceCore
import SwiftUI

struct HotkeyRecorderView: View {
    @Binding var binding: HotkeyBinding
    @State private var isRecording = false

    var body: some View {
        HStack {
            Text(isRecording ? "Nhấn tổ hợp phím…" : binding.display)
                .fixedSize()
                .font(WarmEditorialTheme.bodyFont(size: 13, weight: .medium))
                .foregroundStyle(WarmEditorialTheme.ink)
                .padding(.horizontal, 10)
                .padding(.vertical, 6)
                .background(WarmEditorialTheme.sunk)
                .clipShape(RoundedRectangle(cornerRadius: 8))
            Button(isRecording ? "Hủy" : "Đổi") {
                isRecording.toggle()
            }
            Button("Mặc định") {
                binding = .default
                isRecording = false
            }
        }
        .background(
            HotkeyCaptureRepresentable(isRecording: $isRecording) { newBinding in
                binding = newBinding
                isRecording = false
            }
        )
    }
}

private struct HotkeyCaptureRepresentable: NSViewRepresentable {
    @Binding var isRecording: Bool
    var onCapture: (HotkeyBinding) -> Void

    func makeNSView(context: Context) -> HotkeyCaptureView {
        let view = HotkeyCaptureView()
        view.onCapture = onCapture
        return view
    }

    func updateNSView(_ nsView: HotkeyCaptureView, context: Context) {
        nsView.isRecording = isRecording
        nsView.onCapture = onCapture
        if isRecording {
            nsView.window?.makeFirstResponder(nsView)
        }
    }
}

final class HotkeyCaptureView: NSView {
    var isRecording = false
    var onCapture: ((HotkeyBinding) -> Void)?

    override var acceptsFirstResponder: Bool { true }

    override func keyDown(with event: NSEvent) {
        guard isRecording else {
            super.keyDown(with: event)
            return
        }
        let modifiers = CarbonHotkey.modifiers(from: event.modifierFlags)
        guard modifiers != 0 else { return }
        let display = HotkeyBinding.displayString(
            keyCode: UInt32(event.keyCode),
            carbonModifiers: modifiers,
            characters: event.charactersIgnoringModifiers
        )
        onCapture?(
            HotkeyBinding(
                keyCode: UInt32(event.keyCode),
                carbonModifiers: modifiers,
                display: display
            )
        )
    }
}
