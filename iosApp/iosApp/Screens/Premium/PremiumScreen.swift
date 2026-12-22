import Shared
import StoreKit
import SwiftUI

/// Paywall, presented as a sheet (D§3): monthly / yearly (highlighted, with the trial) / lifetime from
/// RevenueCat, every price as the App Store formats it. Restore, Terms and Privacy sit under the plans.
struct PremiumScreen: View {
    @Environment(\.dismiss) private var dismiss
    @Environment(\.openURL) private var openURL
    @StateObject private var model = ObservedViewModel({ $0.premiumViewModel() }, state: \.state)
    @State private var showSuccess = false
    @State private var message: String?
    @State private var showsManageSubscriptions = false
    @State private var page = 0
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize

    private var state: PremiumUiState { model.state }

    private struct Plan: Identifiable {
        let product: Shared.StoreProduct
        let title: String
        let period: String
        var detail: String?
        var badge: String?
        let accent: Color
        var id: String { product.id }
    }

    private struct FeatureSlide {
        let title: LocalizedStringResource
        let description: LocalizedStringResource
        let icon: String
        let color: Color
        let bulletPoints: [LocalizedStringResource]
    }

    private var slides: [FeatureSlide] { [
        FeatureSlide(
            title: L10n.resource("premium_s1_title"),
            description: L10n.resource("premium_s1_body"),
            icon: "bolt.circle.fill", color: .neonCyan,
            bulletPoints: [
                L10n.resource("premium_s1_b1"),
                L10n.resource("premium_s1_b2"),
                L10n.resource("premium_s1_b3"),
                L10n.resource("premium_s1_b4"),
                L10n.resource("premium_s1_b5"),
            ]
        ),
        FeatureSlide(
            title: L10n.resource("premium_s2_title"),
            description: L10n.resource("premium_s2_body"),
            icon: "sparkles", color: .purpleAccent,
            bulletPoints: [
                L10n.resource("premium_s2_b1"),
                L10n.resource("premium_s2_b2"),
                L10n.resource("premium_s2_b3"),
            ]
        ),
        FeatureSlide(
            title: L10n.resource("premium_s3_title"),
            description: L10n.resource("premium_s3_body"),
            icon: "rosette", color: .gameGold,
            bulletPoints: [
                L10n.resource("premium_s3_b1"),
                L10n.resource("premium_s3_b2"),
                L10n.resource("premium_s3_b3"),
            ]
        ),
    ] }

    /// Store products as plan cards, in the order the shared state gives them (monthly, yearly, lifetime).
    private var plans: [Plan] {
        state.plans.compactMap { product in
            switch product.kind {
            case .proMonthly:
                return Plan(product: product, title: L10n.string("premium_monthly"), period: L10n.string("premium_per_month"), accent: .neonCyan)
            case .proYearly:
                let detail = [
                    product.showsTrial ? L10n.format("premium_trial_days", Int(product.trialDays)) : nil,
                    product.pricePerMonthText.map { L10n.format("premium_yearly_equiv", $0) },
                ].compactMap { $0 }.joined(separator: " · ")
                let badge = state.yearlySavingsPercent.map { L10n.format("premium_best_value_off", $0.intValue) }
                    ?? L10n.string("premium_best_value")
                return Plan(product: product, title: L10n.string("premium_yearly"), period: L10n.string("premium_per_year"),
                            detail: detail.isEmpty ? nil : detail, badge: badge, accent: .gameGold)
            case .proLifetime:
                return Plan(product: product, title: L10n.string("premium_lifetime"), period: L10n.string("premium_one_time"), accent: .purpleAccent)
            default:
                return nil
            }
        }
    }

    private var selectedPlan: Plan? { plans.first { $0.id == state.selectedProductId } ?? plans.first }

    var body: some View {
        NavigationStack {
            Group {
                if dynamicTypeSize.isAccessibilitySize {
                    // Large text: one scrolling page with every feature listed, then the plans.
                    ScrollView {
                        VStack(spacing: 32) {
                            ForEach(slides.indices, id: \.self) { index in
                                FeatureSlideContent(slide: slides[index], isEmbedded: true)
                            }
                            purchaseSection
                        }
                        .readableWidth()
                    }
                } else {
                    // Wide, short windows (the Duo inner screen, iPad landscape) put the plans beside the
                    // carousel, the same rule as the game screen; otherwise they sit below it.
                    GeometryReader { proxy in
                        let isSideBySide = proxy.size.width >= 700 && proxy.size.width > proxy.size.height * 1.15
                        let layout = isSideBySide
                            ? AnyLayout(HStackLayout(alignment: .center, spacing: 0))
                            : AnyLayout(VStackLayout(spacing: 0))
                        layout {
                            VStack(spacing: 8) {
                                TabView(selection: $page) {
                                    ForEach(slides.indices, id: \.self) { index in
                                        FeatureSlideContent(slide: slides[index], isEmbedded: false).tag(index)
                                    }
                                }
                                .tabViewStyle(.page(indexDisplayMode: .never))
                                // Drawn below the pages rather than over them, so a page that scrolls on a
                                // short screen (the Duo outer screen) never runs under the dots.
                                pageDots
                            }

                            if isSideBySide {
                                CenteredScrollView { purchaseSection }
                                    .frame(width: min(420, proxy.size.width * 0.42))
                            } else {
                                purchaseSection
                            }
                        }
                    }
                }
            }
            .background { ScreenBackground { EmptyView() } }
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button(L10n.string("common_close"), systemImage: "xmark") { dismiss() }
                }
                ToolbarItem(placement: .principal) {
                    Label("Nonocraft Pro", systemImage: "crown.fill")
                        .labelStyle(.titleAndIcon)
                        .font(.app(17, .bold))
                        .foregroundStyle(Color.gameGold)
                }
            }
            .navigationBarTitleDisplayMode(.inline)
            .overlay {
                if state.isProcessing {
                    overlay(opacity: 0.85) {
                        ProgressView().tint(.gameGold).controlSize(.large)
                        Text(L10n.string("premium_processing"))
                            .font(.headline)
                            .foregroundStyle(Color.textPrimary)
                    }
                }
                if showSuccess {
                    overlay(opacity: 0.95) {
                        Image(systemName: "crown.fill")
                            .font(.system(size: 36))
                            .foregroundStyle(Color.gameGold)
                            .frame(width: 80, height: 80)
                            .background(Color.gameGold.opacity(0.2), in: Circle())
                            .symbolEffect(.bounce, value: showSuccess)
                            .accessibilityHidden(true)
                        Text(L10n.string("premium_welcome"))
                            .font(.app(24, .bold))
                            .foregroundStyle(Color.gameGold)
                        Text(L10n.string("premium_welcome_body"))
                            .font(.subheadline)
                            .foregroundStyle(Color.textSecondary)
                    }
                }
            }
        }
        // Sheets don't inherit the dashboard tint on iOS 18, so the close button would turn system blue.
        .tint(.purpleAccent)
        .interactiveDismissDisabled(state.isProcessing)
        .manageSubscriptionsSheet(isPresented: $showsManageSubscriptions)
        .task {
            for await event in model.viewModel.uiEvent {
                switch onEnum(of: event) {
                case .purchaseSuccess(let success):
                    let hints = Int(success.kind?.hints ?? 0)
                    if hints > 0 {
                        show(L10n.format("hints_purchased", hints))
                    } else {
                        // Replace any earlier failure; only "syncing" may stay under the plans.
                        if success.serverConfirmed { message = nil } else { show(L10n.string("premium_syncing")) }
                        showSuccess = true
                        announce(L10n.string("premium_welcome") + " " + L10n.string("premium_welcome_body"))
                        try? await Task.sleep(for: .milliseconds(2500))
                        dismiss()
                    }
                case .purchasePending:
                    show(L10n.string("premium_pending"))
                case .purchaseCancelled:
                    show(L10n.string("premium_cancelled"))
                case .restoreFinished(let restore):
                    show(L10n.string(restore.restoredPro ? "premium_restored" : "premium_nothing_to_restore"))
                case .failed(let failed):
                    show(failed.code.message())
                }
            }
        }
    }

    /// Shows a result under the plans and reads it out to VoiceOver.
    private func show(_ text: String) {
        withAnimation { message = text }
        announce(text)
    }

    private func announce(_ text: String) {
        AccessibilityNotification.Announcement(text).post()
    }

    private var pageDots: some View {
        HStack(spacing: 8) {
            ForEach(slides.indices, id: \.self) { index in
                Circle()
                    .fill(index == page ? slides[index].color : Color.surfaceVariantDark)
                    .frame(width: 7, height: 7)
            }
        }
        .animation(.easeInOut(duration: 0.2), value: page)
        .padding(.bottom, 4)
        .accessibilityElement()
        .accessibilityLabel(L10n.format("common_page_of", page + 1, slides.count))
    }

    private var purchaseSection: some View {
        VStack(spacing: 8) {
            if state.isPro {
                ProStatusCard(entitlement: state.entitlement) { showsManageSubscriptions = true }
            } else if state.isLoading {
                ProgressView().tint(.gameGold).controlSize(.large).padding(24)
            } else if state.error != nil || plans.isEmpty {
                VStack(spacing: 8) {
                    Text(L10n.string("premium_load_failed"))
                        .font(.subheadline)
                        .foregroundStyle(Color.textSecondary)
                        .multilineTextAlignment(.center)
                    Button(L10n.string("game_retry")) { model.viewModel.load() }
                        .font(.headline)
                        .foregroundStyle(Color.neonCyan)
                        .frame(minHeight: 44)
                }
                .padding(.vertical, 8)
            } else if let selectedPlan {
                ForEach(plans) { plan in
                    PlanSelectionCard(plan: plan, isSelected: plan.id == selectedPlan.id) {
                        model.viewModel.selectPlan(productId: plan.id)
                    }
                }

                Button {
                    model.viewModel.purchase(productId: nil)
                } label: {
                    Text(ctaTitle(selectedPlan))
                        .font(.app(17, .bold))
                        .foregroundStyle(Color.onNeon)
                        .multilineTextAlignment(.center)
                        .fixedSize(horizontal: false, vertical: true)
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 6)
                }
                .buttonStyle(.appGlassProminent)
                .tint(selectedPlan.accent)
                .disabled(state.isProcessing)
                .animation(.easeInOut(duration: 0.2), value: selectedPlan.id)
                .padding(.top, 4)

                // Lifetime is a one-time purchase: no renewal terms to show.
                // Its place stays, so the plans don't move under the finger when the choice changes.
                Group {
                    Text(selectedPlan.product.kind == .proLifetime ? "" : renewalNote(selectedPlan.product))
                        .lineLimit(2...)
                        .font(.caption2)
                        .foregroundStyle(Color.textSecondary)
                        .multilineTextAlignment(.center)
                        .fixedSize(horizontal: false, vertical: true)
                        .padding(.horizontal, 8)
                }
            }

            if let message {
                Text(message)
                    .font(.subheadline)
                    .foregroundStyle(Color.textPrimary)
                    .multilineTextAlignment(.center)
                    .fixedSize(horizontal: false, vertical: true)
                    .frame(maxWidth: .infinity)
                    .padding(12)
                    .background(Color.surfaceDark, in: RoundedRectangle(cornerRadius: 12, style: .continuous))
                    .accessibilityHidden(true) // announced when it appears
            }

            legalLinks
        }
        .padding(.horizontal, 24)
        .padding(.bottom, 16)
        .frame(maxWidth: 560)
    }

    /// Restore, Terms of Use and Privacy Policy: required next to subscriptions.
    private var legalLinks: some View {
        ViewThatFits(in: .horizontal) {
            HStack(spacing: 16) { legalButtons }
            VStack(spacing: 4) { legalButtons }
        }
        .font(.footnote.weight(.semibold))
        .foregroundStyle(Color.textSecondary)
        .padding(.top, 4)
    }

    @ViewBuilder private var legalButtons: some View {
        if !state.isPro {
            Button(L10n.string("premium_restore")) { model.viewModel.restore() }
                .disabled(state.isProcessing)
                .frame(minHeight: 44)
        }
        Button(L10n.string("premium_terms")) { open(Constants.shared.TERMS_OF_SERVICE_URL) }
            .frame(minHeight: 44)
        Button(L10n.string("premium_privacy")) { open(Constants.shared.PRIVACY_POLICY_URL) }
            .frame(minHeight: 44)
    }

    private func open(_ link: String) {
        if let url = URL(string: link) { openURL(url) }
    }

    private func ctaTitle(_ plan: Plan) -> String {
        if plan.product.showsTrial { return L10n.string("premium_start_trial") }
        if plan.product.kind == .proLifetime { return L10n.format("premium_buy_lifetime", plan.product.priceText) }
        return L10n.format("premium_continue_with_price", plan.product.priceText, plan.period)
    }

    private func renewalNote(_ product: Shared.StoreProduct) -> String {
        product.showsTrial
            ? L10n.format("premium_trial_then", Int(product.trialDays), product.priceText)
            : L10n.string("premium_renewal_note")
    }

    private func overlay<Content: View>(opacity: Double, @ViewBuilder content: () -> Content) -> some View {
        ZStack {
            Color.backgroundDark.opacity(opacity).ignoresSafeArea()
            VStack(spacing: 16, content: content)
                .multilineTextAlignment(.center)
                .padding(24)
        }
        .transition(.opacity)
    }

    /// Shown instead of the plans once Pro is active: what kind and until when, and a way to manage it.
    private struct ProStatusCard: View {
        let entitlement: Entitlement
        let onManage: () -> Void

        private var statusText: String {
            let date = entitlement.expiresAtMillis.map {
                Date(timeIntervalSince1970: TimeInterval($0.int64Value) / 1000).formatted(date: .long, time: .omitted)
            }
            if entitlement.isLifetime || date == nil { return L10n.string("premium_active_lifetime") }
            guard let date else { return L10n.string("premium_welcome_body") }
            if entitlement.isTrial { return L10n.format("premium_active_trial", date) }
            if entitlement.willRenew { return L10n.format("premium_active_renews", date) }
            return L10n.format("premium_active_ends", date)
        }

        var body: some View {
            VStack(spacing: 8) {
                Label(L10n.string("premium_active_title"), systemImage: "crown.fill")
                    .font(.app(20, .bold))
                    .foregroundStyle(Color.gameGold)
                Text(statusText)
                    .font(.subheadline)
                    .foregroundStyle(Color.textSecondary)
                    .multilineTextAlignment(.center)
                    .fixedSize(horizontal: false, vertical: true)
                if !entitlement.isLifetime {
                    Button(L10n.string("premium_manage"), action: onManage)
                        .font(.headline)
                        .foregroundStyle(Color.gameGold)
                        .frame(minHeight: 44)
                }
            }
            .frame(maxWidth: .infinity)
            .padding(16)
            .background(Color.gameGold.opacity(0.08), in: RoundedRectangle(cornerRadius: 16, style: .continuous))
            .overlay(RoundedRectangle(cornerRadius: 16, style: .continuous).stroke(Color.gameGold, lineWidth: 1))
            .accessibilityElement(children: .combine)
        }
    }

    private struct FeatureSlideContent: View {
        let slide: FeatureSlide
        /// In the large-text page, which scrolls as a whole; otherwise a carousel page that scrolls itself.
        let isEmbedded: Bool

        var body: some View {
            if isEmbedded {
                content
            } else {
                CenteredScrollView { content }
            }
        }

        private var content: some View {
            VStack(spacing: 0) {
                Image(systemName: slide.icon)
                    .font(.system(size: 24))
                    .foregroundColor(slide.color)
                    .frame(width: 52, height: 52)
                    .background(slide.color.opacity(0.15))
                    .clipShape(Circle())
                    .accessibilityHidden(true)

                Text(slide.title)
                    .font(.app(20, .bold))
                    .foregroundColor(.textPrimary)
                    .multilineTextAlignment(.center)
                    // Long Turkish words ("Kişiselleştirin") would break mid-word at the largest sizes.
                    .minimumScaleFactor(0.5)
                    .dynamicTypeSize(...DynamicTypeSize.accessibility2)
                    .padding(.top, 10)
                    .accessibilityAddTraits(.isHeader)

                Text(slide.description)
                    .font(.subheadline)
                    .foregroundColor(.textSecondary)
                    .multilineTextAlignment(.center)
                    .padding(.horizontal, 16)
                    .padding(.top, 2)

                VStack(alignment: .leading, spacing: 8) {
                    ForEach(slide.bulletPoints.indices, id: \.self) { index in
                        let point = slide.bulletPoints[index]
                        HStack(alignment: .top, spacing: 12) {
                            Image(systemName: "checkmark")
                                .font(.system(size: 14, weight: .bold))
                                .foregroundColor(slide.color)
                                .frame(width: 20, height: 20)
                                .accessibilityHidden(true) // the symbol reads as "Selected"
                            Text(point)
                                .font(.subheadline)
                                .foregroundColor(.textPrimary)
                        }
                    }
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(.top, 14)
            }
            .padding(.horizontal, 32)
            .padding(.top, isEmbedded ? 8 : 0)
        }
    }

    private struct PlanSelectionCard: View {
        let plan: Plan
        let isSelected: Bool
        let action: () -> Void

        @Environment(\.dynamicTypeSize) private var dynamicTypeSize

        var body: some View {
            Button(action: action) {
                VStack(alignment: .leading, spacing: 8) {
                    if let badge = plan.badge {
                        Text(badge)
                            .font(.caption2.weight(.heavy))
                            .kerning(1)
                            .foregroundStyle(Color.onNeon)
                            .padding(.horizontal, 8)
                            .padding(.vertical, 3)
                            .background(plan.accent, in: Capsule())
                    }
                    AdaptiveStack(spacing: 8) {
                        VStack(alignment: .leading, spacing: 4) {
                            Text(plan.title)
                                .font(.app(16, .semibold))
                                .foregroundColor(.textPrimary)
                            if let detail = plan.detail {
                                Text(detail)
                                    .font(.footnote)
                                    .fixedSize(horizontal: false, vertical: true)
                                    .foregroundColor(.textMuted)
                            }
                        }
                        Spacer(minLength: 0)
                        VStack(alignment: dynamicTypeSize.isAccessibilitySize ? .leading : .trailing, spacing: 0) {
                            Text(plan.product.priceText)
                                .font(.app(20, .bold))
                                .foregroundColor(.textPrimary)
                            Text(plan.period)
                                .font(.footnote)
                                .foregroundColor(.textMuted)
                        }
                    }
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(.horizontal, 16)
                .padding(.vertical, 11)
                .background(isSelected ? plan.accent.opacity(0.08) : Color.surfaceDark)
                .clipShape(RoundedRectangle(cornerRadius: 16))
                .overlay(
                    RoundedRectangle(cornerRadius: 16)
                        .stroke(isSelected ? plan.accent : Color.borderDark, lineWidth: isSelected ? 2 : 1)
                )
                .animation(.easeInOut(duration: 0.2), value: isSelected)
            }
            .buttonStyle(.plain)
            .accessibilityElement(children: .ignore)
            .accessibilityLabel(
                [plan.badge, L10n.format("premium_plan_a11y", plan.title, plan.product.priceText, plan.period), plan.detail]
                    .compactMap { $0 }.joined(separator: ", ")
            )
            .accessibilityAddTraits(isSelected ? [.isButton, .isSelected] : .isButton)
        }
    }
}
