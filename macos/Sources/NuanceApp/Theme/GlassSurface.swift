import SwiftUI

// Liquid Glass needs the macOS 26 SDK (Swift 6.2) to compile and macOS 26 to run.
// CI builds with Xcode 16 and the app supports macOS 15, so both checks are required.
// Without them, `swift build` fails on the macos-15 runner.
extension View {
    /// Glass for layers that float over content. Do not put it behind long text or on other glass.
    @ViewBuilder
    func glassSurface(in shape: some InsettableShape) -> some View {
        #if compiler(>=6.2)
        if #available(macOS 26, *) {
            glassEffect(.regular, in: shape)
        } else {
            materialSurface(in: shape)
        }
        #else
        materialSurface(in: shape)
        #endif
    }

    /// macOS 26 puts glass behind toolbar items by itself. Older systems need our own background.
    @ViewBuilder
    func toolbarSurface(in shape: some InsettableShape) -> some View {
        #if compiler(>=6.2)
        if #available(macOS 26, *) {
            self
        } else {
            materialSurface(in: shape)
        }
        #else
        materialSurface(in: shape)
        #endif
    }

    private func materialSurface(in shape: some InsettableShape) -> some View {
        background(.regularMaterial, in: shape)
            .overlay(shape.strokeBorder(WarmEditorialTheme.border))
            .shadow(color: .black.opacity(0.14), radius: 14, y: 6)
    }
}
