import Shared
import SwiftUI

struct SplashScreen: View {
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    let onFinished: (SplashDestination) -> Void

    @StateObject private var store = ViewModelStore()
    @State private var logoVisible = false
    @State private var nameVisible = false
    @State private var tagVisible = false

    /// The entrance plays at once; the app opens as soon as it is done and the session is ready (as on Android).
    private let nameStart = 0.18, tagStart = 0.32, minimumShown = 1.25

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
            SplashLoader()
                .opacity(tagVisible ? 1 : 0)
                .padding(.bottom, 64)
        }
        .task {
            withAnimation(.easeOut(duration: 0.52)) { logoVisible = true }
            withAnimation(.easeOut(duration: 0.52).delay(nameStart)) { nameVisible = true }
            withAnimation(.easeOut(duration: 0.52).delay(tagStart)) { tagVisible = true }

            async let minimumTime: Void = { try? await Task.sleep(for: .seconds(minimumShown)) }()
            let destination = await resolvedDestination()
            await minimumTime
            if let destination, !Task.isCancelled {
                onFinished(destination)
            }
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

/// A rounded line with a soft light gliding through it.
private struct SplashLoader: View {
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    private let width: CGFloat = 120
    private let glow: CGFloat = 66

    var body: some View {
        Capsule()
            .fill(Color.neonCyan.opacity(0.16))
            .overlay(alignment: .leading) {
                if reduceMotion {
                    Color.neonCyan.opacity(0.6).frame(width: width / 2)
                } else {
                    // Read off the clock, so a busy launch never leaves it standing still or jumping back.
                    TimelineView(.animation) { context in
                        let t = context.date.timeIntervalSinceReferenceDate.truncatingRemainder(dividingBy: 1.1) / 1.1
                        LinearGradient(colors: [.clear, .neonCyan, .clear], startPoint: .leading, endPoint: .trailing)
                            .frame(width: glow)
                            .offset(x: -glow + (width + glow) * (t * t * (3 - 2 * t)))
                    }
                }
            }
            .frame(width: width, height: 4)
            .clipShape(Capsule())
            .accessibilityHidden(true)
    }
}
