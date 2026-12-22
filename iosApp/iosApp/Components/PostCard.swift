import Shared
import SwiftUI

enum PostCardAction {
    case like, comment, play, more, profile, follow
}

struct PostCard: View {
    let post: PostItem
    var showFollowButton = true
    /// Like, comment and the post menu; off for local drafts, which aren't posts yet.
    var showSocialActions = true
    let onAction: (PostCardAction) -> Void

    private var showsPicture: Bool { post.showsPicture() }
    private var isSolved: Bool { post.isSolved || post.bestRating != nil }

    private var accent: Color { Color(boardInkArgb: post.accentColor) }

    @ScaledMetric(relativeTo: .subheadline) private var avatarSize: CGFloat = 36
    @State private var showsShare = false

    var body: some View {
        DashboardCard(cornerRadius: 20) {
            VStack(spacing: 16) {
                header
                if post.isPinned {
                    Label(L10n.string("post_editors_pick"), systemImage: "pin.fill")
                        .font(.caption.weight(.bold))
                        .foregroundStyle(Color.gameGold)
                        .frame(maxWidth: .infinity, alignment: .leading)
                }
                preview
                if let made = post.madeWith() {
                    MadeWithLabel(made: made).frame(maxWidth: .infinity, alignment: .leading)
                }
                if showSocialActions { stats }
                footer
            }
            .padding(16)
        }
    }

    private var header: some View {
        AdaptiveStack(spacing: 8) {
            Button { onAction(.profile) } label: {
                HStack(spacing: 12) {
                    UserAvatar(puzzleId: post.authorAvatarPuzzleId, name: DisplayText.author(post.author), size: avatarSize, accent: accent)
                    VStack(alignment: .leading, spacing: 2) {
                        Text(DisplayText.handle(post.author))
                            .font(.app(14, .bold))
                            .foregroundColor(.textPrimary)
                        Text(DisplayText.relativeTime(post.createdAtEpochMillis))
                            .font(.caption)
                            .foregroundColor(.textMuted)
                    }
                }
            }
            .buttonStyle(.plain)

            Spacer(minLength: 0)

            HStack(spacing: 8) {
                if showFollowButton {
                    // The font sits on the text: on the button, the glass style replaces it with a larger one.
                    Button { onAction(.follow) } label: {
                        Text(L10n.string(post.isFollowed ? "post_following" : "post_follow")).font(.app(13, .bold))
                    }
                        .foregroundStyle(post.isFollowed ? Color.textPrimary : Color.onNeon)
                        .buttonStyle(post.isFollowed ? AppGlassButtonStyle.appGlass : .appGlassProminent)
                        .tint(.neonCyan)
                        .controlSize(.small)
                }

                if showSocialActions { Button { onAction(.more) } label: {
                    Image(systemName: "ellipsis")
                        .font(.title3.weight(.semibold))
                        .foregroundColor(.textMuted)
                        .frame(minWidth: 44, minHeight: 44)
                        .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                .accessibilityLabel(L10n.string("post_more_options")) }
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    @ViewBuilder private var preview: some View {
        if showsPicture { picture } else { hiddenPicture }
    }

    /// An unsolved level or daily: its colours as a pattern and a question mark, never the answer.
    private var hiddenPicture: some View {
        CoverArt(cells: post.coverCells(rows: 7, cols: 14), opacity: 0.55)
            .aspectRatio(2, contentMode: .fit)
            .overlay {
                Text(verbatim: "?")
                    .font(.system(size: 28, weight: .bold, design: .rounded))
                    .foregroundStyle(Color.neonCyan)
                    .frame(width: 56, height: 56)
                    .background(Color.backgroundDark, in: Circle())
                    .overlay(Circle().stroke(Color.neonCyan, lineWidth: 2))
            }
            .padding(16)
            .background(Color.backgroundDark)
            .clipShape(RoundedRectangle(cornerRadius: 12))
            .overlay(RoundedRectangle(cornerRadius: 12).stroke(Color.borderDark, lineWidth: 1))
            .accessibilityElement(children: .ignore)
            .accessibilityLabel(L10n.string("post_hidden_a11y"))
    }

    private var picture: some View {
        let rows = post.pattern.map { $0.map(\.intValue) }
        let inks = post.inkColors
        return VStack(spacing: 3) {
            ForEach(rows.indices, id: \.self) { row in
                HStack(spacing: 3) {
                    ForEach(rows[row].indices, id: \.self) { col in
                        RoundedRectangle(cornerRadius: 2)
                            .fill(rows[row][col] > 0 ? inks[safe: rows[row][col] - 1] ?? accent : Color.surfaceVariantDark)
                            .aspectRatio(1, contentMode: .fit)
                    }
                }
            }
        }
        .padding(16)
        .frame(maxWidth: .infinity)
        .background(Color.backgroundDark)
        .clipShape(RoundedRectangle(cornerRadius: 12))
        .overlay(RoundedRectangle(cornerRadius: 12).stroke(Color.borderDark, lineWidth: 1))
        .accessibilityHidden(true)
    }

    private var stats: some View {
        HStack(spacing: 20) {
            Button { onAction(.like) } label: {
                HStack(spacing: 6) {
                    Image(systemName: post.isLiked ? "heart.fill" : "heart")
                        .font(.title3)
                        .foregroundColor(post.isLiked ? .dangerRed : .textPrimary)
                    Text("\(post.likes)")
                        .font(.app(14, .medium))
                        .foregroundColor(.textPrimary)
                }
                .frame(minHeight: 44)
                .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            .accessibilityLabel(L10n.format("post_like_a11y", post.likes))
            .accessibilityValue(post.isLiked ? L10n.string("post_liked") : "")

            Button { onAction(.comment) } label: {
                HStack(spacing: 6) {
                    Image(systemName: "bubble.left")
                        .font(.title3)
                    Text("\(post.comments)")
                        .font(.app(14, .medium))
                }
                .foregroundColor(.textPrimary)
                .frame(minHeight: 44)
                .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            .accessibilityLabel(L10n.format("post_comments_a11y", post.comments))

            Button { showsShare = true } label: {
                Image(systemName: "square.and.arrow.up")
                    .font(.title3)
                    .foregroundColor(.textPrimary)
                    .frame(minWidth: 44, minHeight: 44)
                    .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            .accessibilityLabel(L10n.string("share_a11y"))
            .modifier(ShareChoiceModifier(isPresented: $showsShare, sharesImage: showsPicture) { post.toShareContent() })

            Spacer()
        }
    }

    private var footer: some View {
        AdaptiveStack(spacing: 10) {
            VStack(alignment: .leading, spacing: 2) {
                Text(post.displayTitle)
                    .font(.app(15, .bold))
                    .foregroundColor(.textPrimary)
                    .lineLimit(1)
                Text([DisplayText.boardSize(post.size), post.difficulty?.label].compactMap { $0 }.joined(separator: " · "))
                    .font(.footnote)
                    .foregroundColor(.textMuted)
                if isSolved {
                    HStack(spacing: 6) {
                        Label(L10n.string("post_solved"), systemImage: "checkmark.circle.fill")
                            .font(.caption.weight(.bold))
                            .foregroundStyle(Color.brightGreen)
                        if let rating = post.bestRating?.intValue {
                            HStack(spacing: 2) {
                                ForEach(0..<3, id: \.self) { i in
                                    Image(systemName: i < rating ? "star.fill" : "star")
                                        .foregroundStyle(i < rating ? Color.gameGold : Color.textMuted)
                                }
                            }
                            .font(.caption)
                            .accessibilityElement(children: .ignore)
                            .accessibilityLabel(L10n.format("post_best_rating_a11y", rating))
                        }
                    }
                    .padding(.top, 2)
                }
            }
            Spacer(minLength: 0)
            Button { onAction(.play) } label: {
                Label(L10n.string(post.isDraft ? "common_edit" : isSolved ? "post_play_again" : "common_play"), systemImage: post.isDraft ? "pencil" : isSolved ? "arrow.counterclockwise" : "play.fill")
                    .font(.subheadline.weight(.bold))
                    .foregroundStyle(Color.onNeon)
            }
            .buttonStyle(.appGlassProminent)
            .tint(.neonCyan)
            .accessibilityIdentifier("post_play")
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(12)
        .background(Color.surfaceVariantDark)
        .clipShape(RoundedRectangle(cornerRadius: 14))
    }
}
