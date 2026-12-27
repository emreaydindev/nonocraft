import PhotosUI
import Shared
import SwiftUI
import UIKit

/// Marks cells the AI hint changed.
let aiChangedMark = Color(hex: 0x22D3EE)

/// The editor's AI tools (D§5): prompt, photo, colorize (Pro) and the fix for an unsolvable drawing.
struct AiToolsCard: View {
    let state: CraftingUiState
    let onEvent: (CraftingUiEvent) -> Void

    var body: some View {
        if state.ai.isAvailable {
            VStack(alignment: .leading, spacing: 10) {
                Label(L10n.string("crafting_ai_title"), systemImage: "sparkles")
                    .font(.app(15, .bold))
                    .foregroundStyle(Color.textPrimary)
                    .accessibilityAddTraits(.isHeader)
                if state.canAskAiHint, Shop.isOpen || !state.isProOnly(feature: .hint) {
                    row("wand.and.stars", "crafting_ai_hint", .hint, highlight: true) { onEvent(CraftingUiEventAskAiHint.shared) }
                    Text(L10n.string("crafting_ai_hint_info")).font(.caption).foregroundStyle(Color.textMuted)
                }
                row("sparkles", "crafting_ai_prompt", .generate) { onEvent(CraftingUiEventOpenAiPrompt.shared) }
                row("camera", "crafting_ai_photo", .photo) { onEvent(CraftingUiEventStartPhoto.shared) }
                    // On the row itself, so the source menu opens next to it.
                    .modifier(AiPhotoFlow(state: state, onEvent: onEvent))
                row("paintpalette", "crafting_ai_colorize", .colorize, enabled: state.canColorize) { onEvent(CraftingUiEventColorize.shared) }
                if state.canColorize, !state.hasTitle, !state.isProOnly(feature: .colorize) {
                    Text(L10n.string("crafting_ai_colorize_hint")).font(.caption).foregroundStyle(Color.textMuted)
                }
            }
            .padding(12)
            .appGlass(in: RoundedRectangle(cornerRadius: 20, style: .continuous))
        }
    }

    /// Nothing for an AI feature the shop could unlock while the shop is closed.
    @ViewBuilder
    private func row(_ symbol: String, _ key: String, _ feature: AiFeature, enabled: Bool = true, highlight: Bool = false, action: @escaping () -> Void) -> some View {
        if Shop.isOpen || !state.isProOnly(feature: feature) {
            rowButton(symbol, key, feature, enabled: enabled, highlight: highlight, action: action)
        }
    }

    private func rowButton(_ symbol: String, _ key: String, _ feature: AiFeature, enabled: Bool, highlight: Bool, action: @escaping () -> Void) -> some View {
        let ai = state.ai
        let proOnly = state.isProOnly(feature: feature)
        let trailing = proOnly ? L10n.string("crafting_ai_pro") : state.isQuotaPending ? ""
            : feature == .generate && ai.canWatchAdToDraw ? L10n.string("crafting_ai_ad_more")
            : L10n.format("crafting_ai_left", Int(ai.remaining(feature: feature)))
        let active = enabled && !ai.isRunning
        return Button(action: action) {
            HStack(spacing: 10) {
                Image(systemName: symbol).foregroundStyle(active ? Color.neonCyan : Color.textMuted).frame(width: 22)
                Text(L10n.string(key)).font(.app(15, .semibold)).foregroundStyle(active ? Color.textPrimary : Color.textMuted)
                Spacer(minLength: 6)
                if proOnly { Image(systemName: "lock.fill").font(.caption).foregroundStyle(Color.gameGold) }
                Text(trailing).font(.caption).foregroundStyle(proOnly ? Color.gameGold : Color.textSecondary)
            }
            .padding(.horizontal, 12)
            .frame(minHeight: 48)
            .background(highlight ? Color.neonCyan.opacity(0.14) : Color.surfaceVariantDark.opacity(0.6), in: RoundedRectangle(cornerRadius: 12, style: .continuous))
            .overlay(RoundedRectangle(cornerRadius: 12, style: .continuous).stroke(highlight ? Color.neonCyan : Color.borderDark, lineWidth: 1))
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .disabled(!active)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(L10n.string(key))
        .accessibilityValue(trailing)
        .accessibilityAddTraits(.isButton)
    }
}

private extension CraftingAiState {
    var stepText: String {
        switch step {
        case .generating: L10n.string("crafting_ai_step_drawing")
        case .retrying: L10n.string("crafting_ai_step_retrying")
        case .checking: L10n.string("crafting_ai_step_checking")
        default: L10n.string("crafting_ai_step_sending")
        }
    }
}

/// Covers the board while AI works on it: what it is doing, and Cancel. Only the board waits; the rest of
/// the page keeps working.
struct AiBoardProgress: View {
    let ai: CraftingAiState
    let onEvent: (CraftingUiEvent) -> Void

    var body: some View {
        VStack(spacing: 14) {
            ProgressView().controlSize(.large).tint(.neonCyan)
            Text(ai.stepText).font(.app(16, .bold)).foregroundStyle(.white).multilineTextAlignment(.center)
            Button(L10n.string("crafting_ai_cancel")) { onEvent(CraftingUiEventCancelAi.shared) }
                .font(.app(15, .bold))
                .tint(.neonCyan)
                .frame(minHeight: 44)
        }
        .padding(16)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(Color.black.opacity(0.7), in: RoundedRectangle(cornerRadius: 8, style: .continuous))
        .contentShape(Rectangle())
        .onAppear { UIAccessibility.post(notification: .announcement, argument: ai.stepText) }
    }
}

/// Progress while a request runs; the last notice or error for a few seconds after.
struct AiStatusView: View {
    let state: CraftingUiState
    let onEvent: (CraftingUiEvent) -> Void

    var body: some View {
        let ai = state.ai
        Group {
            if let text {
                HStack(spacing: 8) {
                    if ai.isRunning { ProgressView().controlSize(.small).tint(.neonCyan) }
                    Text(text)
                        .font(.footnote)
                        .foregroundStyle(ai.error != nil ? Color.gameGold : ai.notice != nil ? Color.brightGreen : Color.textSecondary)
                        .frame(maxWidth: .infinity, alignment: .leading)
                    if ai.isRunning {
                        Button(L10n.string("crafting_ai_cancel")) { onEvent(CraftingUiEventCancelAi.shared) }
                            .tint(.neonCyan)
                    }
                }
                .accessibilityElement(children: .combine)
            }
        }
        .task(id: ai.notice) {
            guard ai.notice != nil else { return }
            UIAccessibility.post(notification: .announcement, argument: text ?? "")
            try? await Task.sleep(for: .seconds(5))
            onEvent(CraftingUiEventAiNoticeShown.shared)
        }
        .task(id: ai.error) {
            guard ai.error != nil else { return }
            UIAccessibility.post(notification: .announcement, argument: text ?? "")
            try? await Task.sleep(for: .seconds(6))
            onEvent(CraftingUiEventAiErrorShown.shared)
        }
    }

    private var text: String? {
        let ai = state.ai
        if ai.isRunning {
            return ai.stepText
        }
        if let error = ai.error { return error.message() }
        switch ai.notice {
        case .applied: return L10n.string("crafting_ai_notice_applied")
        case .templateUsed: return L10n.string("crafting_ai_notice_template")
        case .alreadySolvable: return L10n.string("crafting_ai_notice_solvable")
        default: return nil
        }
    }
}

/// The prompt sheet: one line of text, the board size it will make, Generate and progress.
struct AiPromptSheet: View {
    let state: CraftingUiState
    let onEvent: (CraftingUiEvent) -> Void

    var body: some View {
        let ai = state.ai
        NavigationStack {
            VStack(alignment: .leading, spacing: 14) {
                SyncedTextField(placeholder: L10n.string("crafting_ai_prompt_hint"), value: ai.prompt, autoFocus: true) {
                    onEvent(CraftingUiEventSetAiPrompt(prompt: $0))
                }
                .fieldBox()
                .disabled(ai.isRunning || ai.isWatchingAd)
                Text(L10n.format("crafting_ai_prompt_note", Int(state.size), Int(state.size)))
                    .font(.caption).foregroundStyle(Color.textMuted)
                // An ad that couldn't be shown or wasn't finished; the page behind the sheet can't say it.
                if let error = ai.error {
                    Text(error.message()).font(.footnote).foregroundStyle(Color.gameGold)
                }
                HStack {
                    Text(L10n.format("crafting_ai_left", Int(ai.remaining(feature: .generate))))
                        .font(.caption).foregroundStyle(Color.textSecondary)
                    Spacer()
                    if ai.isWatchingAd { ProgressView().controlSize(.small).tint(.neonCyan) }
                    Button(L10n.string(ai.canWatchAdToDraw || ai.isWatchingAd ? "crafting_ai_ad_generate" : "crafting_ai_generate")) {
                        onEvent(CraftingUiEventGenerateFromPrompt.shared)
                    }
                    .neonProminent(isEnabled: ai.canGenerate)
                }
                Spacer(minLength: 0)
            }
            .padding(20)
            .navigationTitle(L10n.string("crafting_ai_prompt_title"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button(L10n.string("crafting_ai_cancel")) {
                        if ai.isRunning { onEvent(CraftingUiEventCancelAi.shared) }
                        onEvent(CraftingUiEventDismissAiPrompt.shared)
                    }
                }
            }
        }
    }
}

/// Source choice, camera or photo library, then a square crop. The cropped photo is downsampled on
/// the device and only its RGB pixels go to the server.
struct AiPhotoFlow: ViewModifier {
    let state: CraftingUiState
    let onEvent: (CraftingUiEvent) -> Void

    @State private var chooseSource = false
    @State private var showLibrary = false
    @State private var showCamera = false
    @State private var libraryItem: PhotosPickerItem?
    @State private var picked: PickedPhoto?

    func body(content: Content) -> some View {
        content
            .onChange(of: state.ai.pickPhoto) { _, pick in
                guard pick else { return }
                onEvent(CraftingUiEventPhotoPickerShown.shared)
                if UIImagePickerController.isSourceTypeAvailable(.camera) { chooseSource = true } else { showLibrary = true }
            }
            .confirmationDialog(L10n.string("crafting_ai_photo_source"), isPresented: $chooseSource, titleVisibility: .visible) {
                Button(L10n.string("crafting_ai_photo_camera")) { showCamera = true }
                Button(L10n.string("crafting_ai_photo_library")) { showLibrary = true }
                Button(L10n.string("crafting_ai_cancel"), role: .cancel) {}
            }
            .photosPicker(isPresented: $showLibrary, selection: $libraryItem, matching: .images)
            .onChange(of: libraryItem) { _, item in
                guard let item else { return }
                libraryItem = nil
                Task {
                    if let data = try? await item.loadTransferable(type: Data.self), let image = UIImage(data: data) {
                        picked = PickedPhoto(image: image.uprightScaled(maxSide: 1600))
                    }
                }
            }
            .fullScreenCover(isPresented: $showCamera) {
                CameraPicker { image in
                    showCamera = false
                    if let image { picked = PickedPhoto(image: image.uprightScaled(maxSide: 1600)) }
                }
                .ignoresSafeArea()
            }
            .fullScreenCover(item: $picked) { photo in
                PhotoCropView(image: photo.image, onCancel: { picked = nil }) { crop in
                    picked = nil
                    let side = Int(PhotoToPuzzle.companion.sampleSide(size: state.size))
                    Task.detached(priority: .userInitiated) {
                        guard let pixels = photo.image.croppedRgbBase64(crop: crop, side: side) else { return }
                        await MainActor.run { onEvent(CraftingUiEventPhotoReady(pixelsBase64: pixels, side: Int32(side))) }
                    }
                }
            }
    }
}

struct PickedPhoto: Identifiable {
    let id = UUID()
    let image: UIImage
}

/// Pinch to zoom and drag to frame the photo in a square; the photo always covers the square.
private struct PhotoCropView: View {
    let image: UIImage
    let onCancel: () -> Void
    let onUse: (CGRect) -> Void

    @State private var scale: CGFloat = 0
    @State private var offset: CGSize = .zero
    @State private var baseScale: CGFloat = 0
    @State private var baseOffset: CGSize = .zero

    var body: some View {
        NavigationStack {
            GeometryReader { geo in
                let box = min(geo.size.width, geo.size.height) - 32
                let px = CGSize(width: image.size.width * image.scale, height: image.size.height * image.scale)
                let minScale = box / min(px.width, px.height)
                let s = scale > 0 ? scale : minScale
                let o = scale > 0 ? offset : CGSize(width: (box - px.width * minScale) / 2, height: (box - px.height * minScale) / 2)
                ZStack(alignment: .topLeading) {
                    Image(uiImage: image)
                        .resizable()
                        .frame(width: px.width * s, height: px.height * s)
                        .offset(o)
                    thirds(box)
                }
                .frame(width: box, height: box, alignment: .topLeading)
                .clipped()
                .overlay(Rectangle().stroke(Color.neonCyan, lineWidth: 2))
                .contentShape(Rectangle())
                .gesture(
                    SimultaneousGesture(
                        MagnifyGesture().onChanged { v in
                            begin(s, o)
                            let new = min(max(baseScale * v.magnification, minScale), minScale * 6)
                            let k = new / baseScale
                            let centre = CGPoint(x: box / 2, y: box / 2)
                            let zoomed = CGSize(width: centre.x - (centre.x - baseOffset.width) * k, height: centre.y - (centre.y - baseOffset.height) * k)
                            scale = new
                            offset = clamp(zoomed, new, px, box)
                        }.onEnded { _ in baseScale = 0 },
                        DragGesture().onChanged { v in
                            begin(s, o)
                            scale = s
                            offset = clamp(CGSize(width: baseOffset.width + v.translation.width, height: baseOffset.height + v.translation.height), s, px, box)
                        }.onEnded { _ in baseScale = 0 }
                    )
                )
                .accessibilityLabel(L10n.string("crafting_ai_crop_title"))
                .position(x: geo.size.width / 2, y: geo.size.height / 2)
                .toolbar {
                    ToolbarItem(placement: .cancellationAction) { Button(L10n.string("crafting_ai_cancel"), action: onCancel) }
                    ToolbarItem(placement: .confirmationAction) {
                        Button(L10n.string("crafting_ai_crop_use")) {
                            onUse(CGRect(x: -o.width / s, y: -o.height / s, width: box / s, height: box / s))
                        }
                        .tint(.neonCyan)
                    }
                }
            }
            .background(Color.backgroundDark.ignoresSafeArea())
            .navigationTitle(L10n.string("crafting_ai_crop_title"))
            .navigationBarTitleDisplayMode(.inline)
        }
    }

    private func begin(_ s: CGFloat, _ o: CGSize) {
        if baseScale == 0 { baseScale = s; baseOffset = o }
    }

    private func clamp(_ o: CGSize, _ s: CGFloat, _ px: CGSize, _ box: CGFloat) -> CGSize {
        CGSize(width: min(0, max(box - px.width * s, o.width)), height: min(0, max(box - px.height * s, o.height)))
    }

    private func thirds(_ box: CGFloat) -> some View {
        Path { p in
            for i in 1...2 {
                let v = box * CGFloat(i) / 3
                p.move(to: CGPoint(x: v, y: 0)); p.addLine(to: CGPoint(x: v, y: box))
                p.move(to: CGPoint(x: 0, y: v)); p.addLine(to: CGPoint(x: box, y: v))
            }
        }
        .stroke(Color.white.opacity(0.35), lineWidth: 1)
        .allowsHitTesting(false)
    }
}

/// The system camera (no SwiftUI equivalent).
private struct CameraPicker: UIViewControllerRepresentable {
    let onDone: (UIImage?) -> Void

    func makeUIViewController(context: Context) -> UIImagePickerController {
        let picker = UIImagePickerController()
        picker.sourceType = .camera
        picker.delegate = context.coordinator
        return picker
    }

    func updateUIViewController(_ uiViewController: UIImagePickerController, context: Context) {}

    func makeCoordinator() -> Coordinator { Coordinator(onDone: onDone) }

    final class Coordinator: NSObject, UIImagePickerControllerDelegate, UINavigationControllerDelegate {
        let onDone: (UIImage?) -> Void
        init(onDone: @escaping (UIImage?) -> Void) { self.onDone = onDone }
        func imagePickerController(_ picker: UIImagePickerController, didFinishPickingMediaWithInfo info: [UIImagePickerController.InfoKey: Any]) {
            onDone(info[.originalImage] as? UIImage)
        }
        func imagePickerControllerDidCancel(_ picker: UIImagePickerController) { onDone(nil) }
    }
}

extension UIImage {
    /// Draws the photo upright (EXIF orientation applied) at most [maxSide] pixels long, scale 1.
    func uprightScaled(maxSide: CGFloat) -> UIImage {
        let px = CGSize(width: size.width * scale, height: size.height * scale)
        let k = min(1, maxSide / max(px.width, px.height))
        let target = CGSize(width: (px.width * k).rounded(), height: (px.height * k).rounded())
        let format = UIGraphicsImageRendererFormat()
        format.scale = 1
        return UIGraphicsImageRenderer(size: target, format: format).image { _ in draw(in: CGRect(origin: .zero, size: target)) }
    }

    /// Crops [crop] (image pixels), scales to [side]×[side] and packs RGB (3 bytes per pixel) as base64.
    func croppedRgbBase64(crop: CGRect, side: Int) -> String? {
        guard let cg = cgImage?.cropping(to: crop.integral) else { return nil }
        var rgba = [UInt8](repeating: 0, count: side * side * 4)
        let drawn: Bool = rgba.withUnsafeMutableBytes { buf in
            guard let ctx = CGContext(
                data: buf.baseAddress, width: side, height: side, bitsPerComponent: 8, bytesPerRow: side * 4,
                space: CGColorSpaceCreateDeviceRGB(), bitmapInfo: CGImageAlphaInfo.noneSkipLast.rawValue
            ) else { return false }
            ctx.interpolationQuality = .high
            ctx.draw(cg, in: CGRect(x: 0, y: 0, width: side, height: side))
            return true
        }
        guard drawn else { return nil }
        var rgb = [UInt8](repeating: 0, count: side * side * 3)
        for i in 0..<(side * side) {
            rgb[i * 3] = rgba[i * 4]
            rgb[i * 3 + 1] = rgba[i * 4 + 1]
            rgb[i * 3 + 2] = rgba[i * 4 + 2]
        }
        return Data(rgb).base64EncodedString()
    }
}
