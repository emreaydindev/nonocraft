import GoogleMobileAds
import SwiftUI
import UIKit

/// A native ad between Explore posts (D§11: one every 6 posts, free players only), labelled
/// "Sponsored / Sponsorlu". Takes no space until an ad has loaded; nothing shows on no fill.
struct NativeAdCard: View {
    let slot: Int
    @StateObject private var loader = NativeAdLoader()

    var body: some View {
        Group {
            if let ad = loader.ad {
                NativeAdViewRepresentable(ad: ad)
                    .fixedSize(horizontal: false, vertical: true)
                    .accessibilityElement(children: .contain)
                    .accessibilityLabel(L10n.format("ad_native_a11y", ad.headline ?? L10n.string("ad_sponsored")))
            } else {
                // An empty Group never appears, so a zero-height placeholder starts the load.
                Color.clear.frame(height: 0).accessibilityHidden(true)
            }
        }
        .onAppear { loader.load(slot: slot) }
    }
}

@MainActor
private final class NativeAdLoader: NSObject, ObservableObject, NativeAdLoaderDelegate {
    @Published var ad: NativeAd?
    private var adLoader: AdLoader?
    private var loadedSlot: Int?

    func load(slot: Int) {
        guard loadedSlot != slot, let unitId = AppServices.ads?.nativeUnitId else { return }
        loadedSlot = slot
        let options = NativeAdViewAdOptions()
        options.preferredAdChoicesPosition = .topRightCorner
        let loader = AdLoader(adUnitID: unitId, rootViewController: nil, adTypes: [.native], options: [options])
        loader.delegate = self
        adLoader = loader
        loader.load(Request())
    }

    nonisolated func adLoader(_ adLoader: AdLoader, didReceive nativeAd: NativeAd) {
        runOnMain { self.ad = nativeAd }
    }

    nonisolated func adLoader(_ adLoader: AdLoader, didFailToReceiveAdWithError error: any Error) {
        // No fill just leaves the slot empty; the feed carries on without it.
        #if DEBUG
        print("Native ad failed: \(error.localizedDescription)")
        #endif
    }
}

/// The ad itself, laid out in UIKit because the SDK measures and tracks a `NativeAdView`.
private struct NativeAdViewRepresentable: UIViewRepresentable {
    let ad: NativeAd

    func makeUIView(context: Context) -> NativeAdView {
        let view = NativeAdView()
        view.backgroundColor = UIColor(Color.surfaceDark)
        view.layer.cornerRadius = 16
        view.layer.borderWidth = 1
        view.layer.borderColor = UIColor(Color.borderDark).cgColor
        view.clipsToBounds = true

        let sponsored = label(.caption1, weight: .bold, color: UIColor(Color.gameGold))
        sponsored.text = L10n.string("ad_sponsored")

        let icon = UIImageView()
        icon.contentMode = .scaleAspectFit
        icon.layer.cornerRadius = 8
        icon.clipsToBounds = true
        icon.widthAnchor.constraint(equalToConstant: 44).isActive = true
        icon.heightAnchor.constraint(equalToConstant: 44).isActive = true

        let headline = label(.headline, weight: .bold, color: UIColor(Color.textPrimary))
        let header = UIStackView(arrangedSubviews: [icon, headline])
        header.spacing = 12
        header.alignment = .center

        let body = label(.subheadline, weight: .regular, color: UIColor(Color.textSecondary))

        let media = MediaView()
        media.contentMode = .scaleAspectFit
        media.heightAnchor.constraint(equalTo: media.widthAnchor, multiplier: 9.0 / 16.0).isActive = true

        let cta = UIButton(type: .system)
        cta.isUserInteractionEnabled = false // the SDK handles the tap on the registered view
        cta.backgroundColor = UIColor(Color.neonCyan)
        cta.setTitleColor(UIColor(Color.onNeon), for: .normal)
        cta.titleLabel?.font = UIFontMetrics(forTextStyle: .body).scaledFont(for: .systemFont(ofSize: 17, weight: .bold))
        cta.titleLabel?.adjustsFontForContentSizeCategory = true
        cta.layer.cornerRadius = 14
        cta.heightAnchor.constraint(greaterThanOrEqualToConstant: 48).isActive = true

        let stack = UIStackView(arrangedSubviews: [sponsored, header, body, media, cta])
        stack.axis = .vertical
        stack.spacing = 12
        stack.translatesAutoresizingMaskIntoConstraints = false
        view.addSubview(stack)
        NSLayoutConstraint.activate([
            stack.leadingAnchor.constraint(equalTo: view.leadingAnchor, constant: 16),
            stack.trailingAnchor.constraint(equalTo: view.trailingAnchor, constant: -16),
            stack.topAnchor.constraint(equalTo: view.topAnchor, constant: 16),
            stack.bottomAnchor.constraint(equalTo: view.bottomAnchor, constant: -16),
        ])

        view.headlineView = headline
        view.bodyView = body
        view.iconView = icon
        view.mediaView = media
        view.callToActionView = cta
        return view
    }

    func updateUIView(_ view: NativeAdView, context: Context) {
        (view.headlineView as? UILabel)?.text = ad.headline
        (view.bodyView as? UILabel)?.text = ad.body
        view.bodyView?.isHidden = ad.body == nil
        (view.iconView as? UIImageView)?.image = ad.icon?.image
        view.iconView?.isHidden = ad.icon == nil
        view.mediaView?.mediaContent = ad.mediaContent
        (view.callToActionView as? UIButton)?.setTitle(ad.callToAction, for: .normal)
        view.callToActionView?.isHidden = ad.callToAction == nil
        view.nativeAd = ad
    }

    func sizeThatFits(_ proposal: ProposedViewSize, uiView: NativeAdView, context: Context) -> CGSize? {
        guard let width = proposal.width, width > 0 else { return nil }
        let size = uiView.systemLayoutSizeFitting(
            CGSize(width: width, height: UIView.layoutFittingCompressedSize.height),
            withHorizontalFittingPriority: .required,
            verticalFittingPriority: .fittingSizeLevel
        )
        return CGSize(width: width, height: size.height)
    }

    private func label(_ style: UIFont.TextStyle, weight: UIFont.Weight, color: UIColor) -> UILabel {
        let label = UILabel()
        let base = UIFont.systemFont(ofSize: UIFont.preferredFont(forTextStyle: style).pointSize, weight: weight)
        label.font = UIFontMetrics(forTextStyle: style).scaledFont(for: base)
        label.adjustsFontForContentSizeCategory = true
        label.textColor = color
        label.numberOfLines = 0
        return label
    }
}
