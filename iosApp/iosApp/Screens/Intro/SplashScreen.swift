import Shared
import SwiftUI

struct SplashScreen: View {
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    let onFinished: (SplashDestination) -> Void

    @StateObject private var store = ViewModelStore()
    @State private var logoVisible = false
    @State private var nameVisible = false
    @State private var tagVisible = false

    @State private var millis: Int64 = 0
    @State private var destination: SplashDestination?

    /// The entrance plays at once; the app opens when the session is ready and the loader has shown its pictures (as on Android).
    private let nameStart = 0.18, tagStart = 0.32

    var body: some View {
        ScreenBackground {
            VStack(spacing: 0) {
                ZStack {
                    RadialGradient(
                        colors: [.neonCyan.opacity(0.18), .neonCyan.opacity(0.06), .clear],
                        center: .center, startRadius: 0, endRadius: 160
                    )
                    .frame(width: 320, height: 320)
                    .opacity(logoVisible ? 0.7 : 0)

                    AppLogo()
                        .frame(width: 140, height: 140)
                        // Reduce Motion: fades in without the zoom.
                        .scaleEffect(logoVisible || reduceMotion ? 1 : 0.88)
                        .opacity(logoVisible ? 1 : 0)
                }
                .frame(height: 140)

                BrandName(size: 34, leadingColor: .textPrimary)
                    .kerning(1)
                    .padding(.top, 28)
                    .opacity(nameVisible ? 1 : 0)
                    .offset(y: nameVisible || reduceMotion ? 0 : 12)

                Text(L10n.string("splash_tagline"))
                    .font(.app(14))
                    .kerning(1)
                    .foregroundColor(.neonCyan.opacity(0.55))
                    .padding(.top, 10)
                    .opacity(tagVisible ? 1 : 0)
            }
        }
        .overlay(alignment: .bottom) {
            SplashLoader(millis: millis)
                .opacity(logoVisible ? 1 : 0)
                .padding(.bottom, 64)
        }
        .task {
            withAnimation(.easeOut(duration: 0.52)) { logoVisible = true }
            withAnimation(.easeOut(duration: 0.52).delay(nameStart)) { nameVisible = true }
            withAnimation(.easeOut(duration: 0.52).delay(tagStart)) { tagVisible = true }

            await runLoader()
            if let destination, !Task.isCancelled {
                onFinished(destination)
            }
        }
        .task { destination = await resolvedDestination() }
    }

    /// Returns on the picture the app opens with: it stays complete while the next screen loads.
    private func runLoader() async {
        let pictures = SplashPictures.shared
        var last = Date()
        while !Task.isCancelled {
            try? await Task.sleep(for: .milliseconds(16))
            let now = Date()
            millis = pictures.advance(millis: millis, sinceLastFrame: Int64(now.timeIntervalSince(last) * 1000))
            last = now
            let isDone = reduceMotion ? pictures.canLeaveStill(millis: millis) : pictures.canLeave(millis: millis)
            if isDone, destination != nil { return }
        }
    }

    /// First destination the ViewModel emits other than `Loading`.
    private func resolvedDestination() async -> SplashDestination? {
        for await destination in store.owner.splashViewModel().destination {
            if case .loading = onEnum(of: destination) { continue }
            return destination
        }
        return nil
    }
}

/// Tiny nonogram pictures that fill in square by square; the first one, still, under Reduce Motion.
private struct SplashLoader: View {
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    let millis: Int64

    var body: some View {
        Canvas { context, size in
            let count = Int(SplashPictures.shared.SIZE)
            let pitch = size.width / CGFloat(count)
            let side = pitch * 0.8
            func square(_ side: CGFloat, row: Int, col: Int) -> Path {
                let rect = CGRect(
                    x: (CGFloat(col) + 0.5) * pitch - side / 2, y: (CGFloat(row) + 0.5) * pitch - side / 2, width: side, height: side
                )
                return Path(roundedRect: rect, cornerRadius: side * 0.22)
            }
            for row in 0..<count {
                for col in 0..<count {
                    context.fill(square(side, row: row, col: col), with: .color(.neonCyan.opacity(0.13)))
                    let fill = reduceMotion
                        ? SplashPictures.shared.still(row: Int32(row), col: Int32(col))
                        : SplashPictures.shared.fill(row: Int32(row), col: Int32(col), millis: millis)
                    guard fill > 0 else { continue }
                    let drawn = side * (0.45 + 0.55 * CGFloat(fill))
                    context.fill(square(drawn, row: row, col: col), with: .color(.neonCyan.opacity(Double(fill))))
                }
            }
        }
        .frame(width: 56, height: 56)
        .accessibilityHidden(true)
    }
}
