import SwiftUI
import shared

// Today's in-office and away time: the bar on Home and the detailed timeline. The layout comes
// from shared code (DayTimelineUi), so both apps show the same day.

/// Today on Home: totals, the day bar and its legend; opens the detailed timeline. While time
/// away can't be counted, explains why and offers to fix it.
struct TodayTimelineCard: View {
    let timeline: DayTimelineUi
    let notice: UiText?
    let showAllow: Bool
    let onOpen: () -> Void
    let onAllow: () -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            Button(action: onOpen) {
                VStack(alignment: .leading, spacing: 12) {
                    HStack {
                        VStack(alignment: .leading, spacing: 2) {
                            Text("Today's time")
                                .font(.headline)
                                .foregroundColor(AppColors.onSurface)
                                .accessibilityAddTraits(.isHeader)
                            Text(timeline.totals.localized)
                                .font(.subheadline)
                                .foregroundColor(AppColors.onSurfaceVariant)
                        }
                        Spacer()
                        Image(systemName: "chevron.right").foregroundColor(AppColors.onSurfaceVariant)
                    }
                    DayTimelineBarView(timeline: timeline)
                    TimelineLegendView()
                }
                .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            .accessibilityHint("Opens today's timeline")

            if let notice {
                HStack(alignment: .center, spacing: 8) {
                    Image(systemName: "info.circle").foregroundColor(AppColors.onSurfaceVariant)
                    Text(notice.localized)
                        .font(.footnote)
                        .foregroundColor(AppColors.onSurfaceVariant)
                        .frame(maxWidth: .infinity, alignment: .leading)
                    if showAllow {
                        Button("Allow", action: onAllow).foregroundColor(AppColors.primary)
                    }
                }
            }
        }
        .padding(16)
        .cardBackground()
    }
}

/// The working day as one bar: green while in the office, striped while away, with markers for
/// check-in, each time away and back, and check-out (or "now"); hour marks underneath.
struct DayTimelineBarView: View {
    let timeline: DayTimelineUi

    private let barTop: CGFloat = 9
    private let barHeight: CGFloat = 12

    var body: some View {
        VStack(spacing: 2) {
            FractionLabelsView(
                items: timeline.markers.compactMap { marker in
                    marker.label.map { (CGFloat(marker.fraction), $0.localized) }
                },
                font: .caption.weight(.semibold),
                color: AppColors.onSurface
            )
            Canvas { context, size in draw(in: &context, size: size) }
                .frame(height: 30)
            FractionLabelsView(
                items: timeline.ticks.map { (CGFloat($0.fraction), $0.label.localized) },
                font: .caption2,
                color: AppColors.onSurfaceVariant
            )
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(timeline.totals.localized)
    }

    private func draw(in context: inout GraphicsContext, size: CGSize) {
        let track = CGRect(x: 0, y: barTop, width: size.width, height: barHeight)
        context.fill(Path(roundedRect: track, cornerRadius: barHeight / 2), with: .color(AppColors.surfaceVariant))

        for segment in timeline.segments {
            let left = CGFloat(segment.startFraction) * size.width
            let right = CGFloat(segment.endFraction) * size.width
            guard right > left else { continue }
            let rect = CGRect(x: left, y: barTop, width: right - left, height: barHeight)
            if segment.inOffice {
                context.fill(Path(roundedRect: rect, cornerRadius: barHeight / 2), with: .color(AppColors.inOffice))
            } else {
                drawAway(in: context, rect: rect)
            }
        }

        for marker in timeline.markers {
            let x = CGFloat(marker.fraction) * size.width
            if marker.kind == TimelineMarkerKind.now {
                var line = Path()
                line.move(to: CGPoint(x: x, y: 2))
                line.addLine(to: CGPoint(x: x, y: size.height))
                context.stroke(line, with: .color(AppColors.primary), lineWidth: 2)
                let center = CGPoint(x: x, y: barTop + barHeight / 2)
                context.fill(Path(ellipseIn: CGRect(x: center.x - 6, y: center.y - 6, width: 12, height: 12)), with: .color(AppColors.background))
                context.fill(Path(ellipseIn: CGRect(x: center.x - 4, y: center.y - 4, width: 8, height: 8)), with: .color(AppColors.primary))
            } else {
                let major = marker.kind == TimelineMarkerKind.checkIn || marker.kind == TimelineMarkerKind.checkOut
                let width: CGFloat = major ? 7 : 5
                var pointer = Path()
                pointer.move(to: CGPoint(x: x - width / 2, y: 0))
                pointer.addLine(to: CGPoint(x: x + width / 2, y: 0))
                pointer.addLine(to: CGPoint(x: x, y: width * 0.8))
                pointer.closeSubpath()
                context.fill(pointer, with: .color(major ? AppColors.onSurface : AppColors.onSurfaceVariant))
            }
        }
    }
}

/// Time away: a light fill with diagonal stripes, so it doesn't rely on colour alone.
private func drawAway(in context: GraphicsContext, rect: CGRect) {
    var layer = context
    layer.clip(to: Path(rect))
    layer.fill(Path(rect), with: .color(AppColors.away.opacity(0.22)))
    var x = rect.minX - rect.height
    while x < rect.maxX {
        var stripe = Path()
        stripe.move(to: CGPoint(x: x, y: rect.maxY))
        stripe.addLine(to: CGPoint(x: x + rect.height, y: rect.minY))
        layer.stroke(stripe, with: .color(AppColors.away), lineWidth: 1.5)
        x += 6
    }
}

/// Labels over or under the bar at fractions of its width, kept inside the edges. A label that
/// would overlap the one before it is left out, so close markers never collide.
private struct FractionLabelsView: View {
    let items: [(CGFloat, String)]
    let font: Font
    let color: Color

    var body: some View {
        FractionLayout(fractions: items.map(\.0)) {
            ForEach(Array(items.enumerated()), id: \.offset) { _, item in
                Text(item.1).font(font).foregroundColor(color).lineLimit(1).fixedSize()
            }
        }
        .frame(maxWidth: .infinity)
        .clipped()
    }
}

private struct FractionLayout: Layout {
    let fractions: [CGFloat]

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        let height = subviews.map { $0.sizeThatFits(.unspecified).height }.max() ?? 0
        return CGSize(width: proposal.width ?? 0, height: height)
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        var lastRight = -CGFloat.infinity
        for (index, subview) in subviews.enumerated() {
            let size = subview.sizeThatFits(.unspecified)
            let center = bounds.minX + fractions[index] * bounds.width
            let x = min(max(center - size.width / 2, bounds.minX), max(bounds.maxX - size.width, bounds.minX))
            if x >= lastRight + 4 {
                subview.place(at: CGPoint(x: x, y: bounds.minY), proposal: .unspecified)
                lastRight = x + size.width
            } else {
                // Overlaps the previous label: placed outside the clipped area
                subview.place(at: CGPoint(x: -10_000, y: bounds.minY), proposal: .unspecified)
            }
        }
    }
}

/// What the bar's colours mean.
struct TimelineLegendView: View {
    var body: some View {
        HStack(spacing: 16) {
            HStack(spacing: 6) {
                Capsule().fill(AppColors.inOffice).frame(width: 16, height: 10)
                Text("In office")
            }
            HStack(spacing: 6) {
                Canvas { context, size in drawAway(in: context, rect: CGRect(origin: .zero, size: size)) }
                    .frame(width: 16, height: 10)
                Text("Away")
            }
        }
        .font(.caption)
        .foregroundColor(AppColors.onSurfaceVariant)
    }
}

/// Today in detail: totals, the day bar, and every check-in, time away and check-out.
struct DayTimelineView: View {
    @StateObject private var model = DayTimelineModel()

    var body: some View {
        Group {
            if let timeline = model.state.timeline {
                ScrollView {
                    VStack(alignment: .leading, spacing: 16) {
                        VStack(alignment: .leading, spacing: 2) {
                            if let date = model.state.dateLabel {
                                Text(date.localized).font(.headline).foregroundColor(AppColors.onSurface)
                            }
                            Text(timeline.totals.localized).font(.subheadline).foregroundColor(AppColors.onSurfaceVariant)
                        }
                        VStack(alignment: .leading, spacing: 12) {
                            DayTimelineBarView(timeline: timeline)
                            TimelineLegendView()
                        }
                        .padding(16)
                        .cardBackground()
                        DayTimelineListView(entries: timeline.entries)
                            .padding(16)
                            .cardBackground()
                    }
                    .padding(16)
                }
            } else {
                Text("Check in to see today's timeline.")
                    .foregroundColor(AppColors.onSurfaceVariant)
                    .multilineTextAlignment(.center)
                    .padding(32)
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
            }
        }
        .background(AppColors.background.ignoresSafeArea())
        .navigationTitle("Today's timeline")
        .navigationBarTitleDisplayMode(.inline)
    }
}

/// The day top to bottom. The line between entries is solid green in the office, dashed while away.
struct DayTimelineListView: View {
    let entries: [TimelineEntryUi]

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            ForEach(Array(entries.enumerated()), id: \.element.id) { index, entry in
                TimelineEntryRow(entry: entry, isLast: index == entries.count - 1)
            }
        }
    }
}

private struct TimelineEntryRow: View {
    let entry: TimelineEntryUi
    let isLast: Bool

    private var dotColor: Color {
        if entry.kind == TimelineMarkerKind.checkIn || entry.kind == TimelineMarkerKind.returned { return AppColors.inOffice }
        if entry.kind == TimelineMarkerKind.left { return AppColors.away }
        if entry.kind == TimelineMarkerKind.now { return AppColors.primary }
        return AppColors.onSurface
    }

    private var hollow: Bool { entry.kind == TimelineMarkerKind.left || entry.kind == TimelineMarkerKind.now }
    private var lineAway: Bool { entry.kind == TimelineMarkerKind.left }

    var body: some View {
        HStack(alignment: .top, spacing: 8) {
            VStack(spacing: 0) {
                Group {
                    if hollow {
                        Circle().strokeBorder(dotColor, lineWidth: 2)
                    } else {
                        Circle().fill(dotColor)
                    }
                }
                .frame(width: 12, height: 12)
                .padding(.top, 4)
                if !isLast {
                    VerticalLine()
                        .stroke(lineAway ? AppColors.away : AppColors.inOffice,
                                style: StrokeStyle(lineWidth: 2, dash: lineAway ? [6, 4] : []))
                        .frame(width: 2)
                        .frame(maxHeight: .infinity)
                }
            }
            .frame(width: 28)

            VStack(alignment: .leading, spacing: 2) {
                HStack(spacing: 0) {
                    Text(entry.time.localized).font(.subheadline.weight(.semibold)).frame(width: 72, alignment: .leading)
                    Text(entry.title.localized).font(.body)
                }
                .foregroundColor(AppColors.onSurface)
                if let detail = entry.detail {
                    Text(detail.localized)
                        .font(.footnote)
                        .foregroundColor(AppColors.onSurfaceVariant)
                        .padding(.leading, 72)
                }
            }
            .padding(.bottom, isLast ? 0 : 20)
            .accessibilityElement(children: .combine)
        }
        .fixedSize(horizontal: false, vertical: true)
    }
}

private struct VerticalLine: Shape {
    func path(in rect: CGRect) -> Path {
        var path = Path()
        path.move(to: CGPoint(x: rect.midX, y: rect.minY))
        path.addLine(to: CGPoint(x: rect.midX, y: rect.maxY))
        return path
    }
}
