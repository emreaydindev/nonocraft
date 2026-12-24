import Shared
import SwiftUI

/// Comments of one puzzle (DECISIONS.md §12): list, post, delete your own, like, report and block.
/// Each presentation gets its own `CommentsViewModel`.
struct CommentsSheet: View {
    let onClose: () -> Void
    let onSignIn: (() -> Void)?
    let onProfile: ((String) -> Void)?
    @StateObject private var model: ObservedViewModel<CommentsViewModel, CommentsUiState>
    @State private var draft = ""
    @State private var reporting: Comment?
    @State private var blocking: Comment?

    init(puzzleId: String, onClose: @escaping () -> Void, onSignIn: (() -> Void)?, onProfile: ((String) -> Void)? = nil) {
        self.onProfile = onProfile
        self.onClose = onClose
        self.onSignIn = onSignIn
        _model = StateObject(wrappedValue: ObservedViewModel({ $0.commentsViewModel(puzzleId: puzzleId) }, state: \.uiState))
    }

    private var state: CommentsUiState { model.state }
    private var viewModel: CommentsViewModel { model.viewModel }

    var body: some View {
        NavigationStack {
            // Below the list, not over it: at the medium height the glass box used to cover the first comment.
            VStack(spacing: 0) {
                content.frame(maxHeight: .infinity)
                composer
            }
                .navigationTitle(L10n.string("post_comments_title"))
                .navigationBarTitleDisplayMode(.inline)
                .toolbar {
                    ToolbarItem(placement: .cancellationAction) {
                        Button(L10n.string("common_close"), systemImage: "xmark", action: onClose)
                    }
                }
        }
        .onChange(of: state.postedCount) { _, _ in draft = "" }
        .sheet(isPresented: .init(get: { state.needsEmailVerification }, set: { if !$0 { viewModel.dismissEmailVerification() } })) {
            EmailVerificationSheet(onVerified: viewModel.onEmailVerified, onCancel: viewModel.dismissEmailVerification)
        }
        .noticeToast(noticeText) { viewModel.dismissNotice() }
        .reportReasonDialog(isPresented: .init(get: { reporting != nil }, set: { if !$0 { reporting = nil } })) { reason in
            if let reporting { viewModel.report(commentId: reporting.id, reason: reason) }
        }
        .blockConfirmation(
            isPresented: .init(get: { blocking != nil }, set: { if !$0 { blocking = nil } }),
            username: DisplayText.author(blocking?.username)
        ) {
            if let blocking { viewModel.blockAuthor(commentId: blocking.id) }
        }
        .alert(L10n.string("feed_sign_in_title"), isPresented: .init(get: { state.showSignInPrompt }, set: { if !$0 { viewModel.dismissSignInPrompt() } })) {
            if let onSignIn {
                Button(L10n.string("crafting_publish_sign_in_button")) {
                    viewModel.dismissSignInPrompt()
                    onSignIn()
                }
            }
            Button(L10n.string("common_not_now"), role: .cancel) { viewModel.dismissSignInPrompt() }
        } message: {
            Text(L10n.string("comments_sign_in_message"))
        }
    }

    @ViewBuilder private var content: some View {
        if state.isLoading {
            ProgressView().tint(.neonCyan).frame(maxWidth: .infinity, maxHeight: .infinity)
        } else if let error = state.error {
            CenteredScrollView { ErrorState(code: error, isCompact: true, onRetry: { viewModel.refresh() }) }
        } else if state.isEmpty {
            ContentUnavailableView(
                L10n.string("post_no_comments"),
                systemImage: "bubble.left.and.bubble.right",
                description: Text(L10n.string("comments_be_first"))
            )
        } else {
            List {
                ForEach(state.comments, id: \.id) { comment in
                    row(comment)
                        .onAppear { if comment.id == state.comments.last?.id { viewModel.loadMore() } }
                }
                if state.isLoadingMore {
                    ProgressView().frame(maxWidth: .infinity).listRowBackground(Color.clear)
                }
            }
            .listStyle(.plain)
            .scrollContentBackground(.hidden)
        }
    }

    private func row(_ comment: Comment) -> some View {
        let name = DisplayText.author(comment.username)
        return HStack(alignment: .top, spacing: 12) {
            Button { onProfile?(comment.userId) } label: {
                UserAvatar(puzzleId: comment.avatarPuzzleId, name: name, size: 36)
            }
            .buttonStyle(.plain)
            .accessibilityHidden(true) // the name next to it opens the same profile
            VStack(alignment: .leading, spacing: 4) {
                HStack(spacing: 8) {
                    Button(DisplayText.handle(comment.username)) { onProfile?(comment.userId) }
                        .font(.subheadline.weight(.bold))
                        .buttonStyle(.plain)
                        .accessibilityHint(L10n.format("post_menu_go_to_profile", name))
                    Text(DisplayText.relativeTime(comment.createdAtEpochMillis))
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }
                Text(comment.text).font(.body)
            }
            Spacer(minLength: 8)
            Button { viewModel.toggleLike(commentId: comment.id) } label: {
                VStack(spacing: 2) {
                    Image(systemName: comment.isLiked ? "heart.fill" : "heart")
                        .foregroundStyle(comment.isLiked ? Color.dangerRed : Color.textSecondary)
                    if comment.likeCount > 0 {
                        Text("\(comment.likeCount)").font(.caption2).foregroundStyle(.secondary)
                    }
                }
                .frame(minWidth: 44, minHeight: 44)
            }
            .buttonStyle(.plain)
            .accessibilityLabel(L10n.string(comment.isLiked ? "post_you_liked" : "comments_like"))
        }
        .listRowBackground(Color.clear)
        .swipeActions { actions(for: comment, name: name) }
        .contextMenu { actions(for: comment, name: name) }
    }

    @ViewBuilder private func actions(for comment: Comment, name: String) -> some View {
        if comment.isOwn {
            Button(L10n.string("comments_delete"), systemImage: "trash", role: .destructive) {
                viewModel.delete(commentId: comment.id)
            }
        } else {
            Button(L10n.string("common_report"), systemImage: "exclamationmark.bubble") { reporting = comment }
                .tint(.orange)
            Button(L10n.format("block_user", name), systemImage: "nosign", role: .destructive) { blocking = comment }
        }
    }

    private var composer: some View {
        let canSend = !draft.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty && !state.isPosting
        return VStack(alignment: .leading, spacing: 6) {
            if let error = state.postError, error != .unauthorized {
                Text(error == .validation ? L10n.string("comments_too_long") : error.message())
                    .font(.footnote)
                    .foregroundStyle(Color.dangerRed)
            }
            HStack(spacing: 10) {
                TextField(L10n.string("post_add_comment"), text: $draft, axis: .vertical)
                    .lineLimit(1...4)
                    .padding(.horizontal, 16)
                    .padding(.vertical, 12)
                    .appGlass(.regular, in: RoundedRectangle(cornerRadius: 22, style: .continuous))

                Button { viewModel.post(text: draft) } label: {
                    if state.isPosting {
                        ProgressView().tint(Color.onNeon)
                    } else {
                        Image(systemName: "arrow.up").fontWeight(.bold).foregroundStyle(Color.onNeon)
                    }
                }
                .buttonStyle(.appGlassProminent)
                .tint(.neonCyan)
                .disabled(!canSend)
                .accessibilityLabel(L10n.string("common_send"))
            }
        }
        .tint(.neonCyan)
        .padding(.horizontal, 16)
        .padding(.vertical, 8)
    }

    private var noticeText: String? {
        switch state.notice {
        case .reported: L10n.string("report_done")
        case .blocked: L10n.string("block_done")
        case .deleted: L10n.string("comments_deleted")
        case .failed: L10n.string("action_failed")
        case nil: nil
        }
    }
}

extension View {
    /// Reason picker for reporting a puzzle, comment or user.
    func reportReasonDialog(isPresented: Binding<Bool>, onPick: @escaping (ReportReason) -> Void) -> some View {
        confirmationDialog(L10n.string("report_title"), isPresented: isPresented, titleVisibility: .visible) {
            ForEach([ReportReason.spam, .offensive, .inappropriate, .copyright, .other], id: \.self) { reason in
                Button(L10n.string(reason.labelKey)) { onPick(reason) }
            }
            Button(L10n.string("common_cancel"), role: .cancel) {}
        }
    }

    /// "Block @name?" with what a block does.
    func blockConfirmation(isPresented: Binding<Bool>, username: String, onConfirm: @escaping () -> Void) -> some View {
        alert(L10n.format("block_confirm_title", username), isPresented: isPresented) {
            Button(L10n.string("block_button"), role: .destructive, action: onConfirm)
            Button(L10n.string("common_cancel"), role: .cancel) {}
        } message: {
            Text(L10n.string("block_confirm_message"))
        }
    }

    /// A short capsule at the bottom for one-off results; it announces itself and goes away after 2 s.
    /// A post-menu result as a toast; a download without Pro opens the paywall instead.
    func feedNotice(_ notice: FeedNotice?, onDone: @escaping () -> Void) -> some View { modifier(FeedNoticeModifier(notice: notice, onDone: onDone)) }

    func noticeToast(_ text: String?, onDone: @escaping () -> Void) -> some View {
        overlay(alignment: .bottom) {
            if let text {
                Text(text)
                    .font(.subheadline.weight(.semibold))
                    .padding(.horizontal, 18)
                    .padding(.vertical, 12)
                    .appGlass(.regular, in: Capsule())
                    .padding(.bottom, 96)
                    .transition(.opacity)
                    .task(id: text) {
                        AccessibilityNotification.Announcement(text).post()
                        try? await Task.sleep(for: .seconds(2))
                        onDone()
                    }
            }
        }
        .animation(.easeInOut(duration: 0.2), value: text)
    }
}

private extension ReportReason {
    var labelKey: String {
        switch self {
        case .spam: "report_reason_spam"
        case .offensive: "report_reason_offensive"
        case .inappropriate: "report_reason_inappropriate"
        case .copyright: "report_reason_copyright"
        case .other: "report_reason_other"
        }
    }
}

private struct FeedNoticeModifier: ViewModifier {
    let notice: FeedNotice?
    let onDone: () -> Void
    @Environment(\.openPremium) private var openPremium

    func body(content: Content) -> some View {
        content
            .noticeToast(notice == .downloadPro ? nil : notice?.message, onDone: onDone)
            .onChange(of: notice) { _, notice in
                guard notice == .downloadPro else { return }
                onDone()
                openPremium()
            }
    }
}
