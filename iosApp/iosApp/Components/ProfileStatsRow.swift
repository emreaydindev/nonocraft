import SwiftUI

/// One number under a profile header; `action` makes it a button (followers / following open their list).
struct ProfileStat: Identifiable {
    let value: Int
    let label: String
    var action: (() -> Void)?
    var id: String { label }
}

/// Puzzles, likes, followers, following in equal columns; labels wrap at large text sizes.
struct ProfileStatsRow: View {
    let stats: [ProfileStat]

    var body: some View {
        HStack(alignment: .top, spacing: 4) {
            ForEach(stats) { stat in
                if let action = stat.action {
                    Button(action: action) { column(stat) }
                        .buttonStyle(.plain)
                } else {
                    column(stat)
                }
            }
        }
    }

    private func column(_ stat: ProfileStat) -> some View {
        VStack(spacing: 0) {
            Text(stat.value, format: .number).font(.app(22, .bold)).foregroundColor(.textPrimary)
            Text(stat.label)
                .font(.footnote)
                .foregroundStyle(Color.textSecondary)
                .multilineTextAlignment(.center)
        }
        .frame(maxWidth: .infinity)
        .contentShape(Rectangle())
        // "12 Followers" as one stop.
        .accessibilityElement(children: .combine)
    }
}
