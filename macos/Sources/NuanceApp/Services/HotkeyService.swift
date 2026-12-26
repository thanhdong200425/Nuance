import AppKit
import Carbon
import Foundation
import NuanceCore

@MainActor
final class HotkeyService {
    var onHotkey: (() -> Void)?
    private(set) var lastStatus: OSStatus = noErr

    private var hotKeyRef: EventHotKeyRef?
    private var handlerRef: EventHandlerRef?

    @discardableResult
    func start(binding: HotkeyBinding) -> Bool {
        installHandlerIfNeeded()
        return register(binding)
    }

    @discardableResult
    func update(binding: HotkeyBinding) -> Bool {
        installHandlerIfNeeded()
        return register(binding)
    }

    func stop() {
        unregister()
        if let handlerRef {
            RemoveEventHandler(handlerRef)
            self.handlerRef = nil
        }
    }

    private func installHandlerIfNeeded() {
        guard handlerRef == nil else { return }
        var eventType = EventTypeSpec(eventClass: OSType(kEventClassKeyboard), eventKind: UInt32(kEventHotKeyPressed))
        let userData = Unmanaged.passUnretained(self).toOpaque()
        InstallEventHandler(
            GetApplicationEventTarget(),
            { _, _, userData -> OSStatus in
                guard let userData else { return noErr }
                let service = Unmanaged<HotkeyService>.fromOpaque(userData).takeUnretainedValue()
                Task { @MainActor in
                    service.onHotkey?()
                }
                return noErr
            },
            1,
            &eventType,
            userData,
            &handlerRef
        )
    }

    @discardableResult
    private func register(_ binding: HotkeyBinding) -> Bool {
        unregister()
        let hotKeyID = EventHotKeyID(signature: OSType(0x4E55414E), id: 1)
        var ref: EventHotKeyRef?
        let status = RegisterEventHotKey(
            binding.keyCode,
            binding.carbonModifiers,
            hotKeyID,
            GetApplicationEventTarget(),
            0,
            &ref
        )
        lastStatus = status
        if status == noErr {
            hotKeyRef = ref
            return true
        }
        return false
    }

    private func unregister() {
        if let hotKeyRef {
            UnregisterEventHotKey(hotKeyRef)
            self.hotKeyRef = nil
        }
    }
}

enum CarbonHotkey {
    static func modifiers(from flags: NSEvent.ModifierFlags) -> UInt32 {
        var carbon: UInt32 = 0
        if flags.contains(.command) { carbon |= HotkeyBinding.cmdKey }
        if flags.contains(.shift) { carbon |= HotkeyBinding.shiftKey }
        if flags.contains(.option) { carbon |= HotkeyBinding.optionKey }
        if flags.contains(.control) { carbon |= HotkeyBinding.controlKey }
        return carbon
    }
}
