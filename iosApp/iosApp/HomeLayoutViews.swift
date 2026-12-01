import SwiftUI
import shared

// The three Home layouts the employee can choose in Profile › Settings › Home layout. All three
// show the same shared state (status, today's time, the main button); only the arrangement differs.

/// Everything a Home layout can ask for.
struct HomeActions {
    let perform: (HomeAction) -> Void
    let openProfile: () -> Void
    let openHistory: () -> Void
    let openTimeline: () -> Void
    let allowBackgroundLocation: () -> Void
}

// MARK: - Status colours

private struct ToneColors {
    let container: Color
    let content: Color
    let dot: Color
}

/// Colours for a strong surface (the status card).
private func heroColors(_ tone: StatusTone) -> ToneColors {
    if tone == StatusTone.ready || tone == StatusTone.inOffice {
        return ToneColors(container: AppColors.readyGreenBottom, content: .white, dot: Color(UIColor(hex: 0x7EE2A1)))
    }
    if tone == StatusTone.away {
        return ToneColors(container: AppColors.tertiaryContainer, content: AppColors.onTertiaryContainer, dot: AppColors.away)
    }
    if tone == StatusTone.problem {
        return ToneColors(container: AppColors.errorContainer, content: AppColors.onErrorContainer, dot: AppColors.error)
    }
    return ToneColors(container: AppColors.surfaceVariant, content: AppColors.onSurface, dot: AppColors.outline)
}

/// Colours for a small chip or dot.
private func chipColors(_ tone: StatusTone) -> ToneColors {
    if tone == StatusTone.ready || tone == StatusTone.inOffice {
        return ToneColors(container: AppColors.inOfficeChip, content: AppColors.onInOfficeChip, dot: AppColors.inOffice)
    }
    if tone == StatusTone.away {
        return ToneColors(container: AppColors.tertiaryContainer, content: AppColors.onTertiaryContainer, dot: AppColors.away)
    }
    if tone == StatusTone.problem {
        return ToneColors(container: AppColors.errorContainer, content: AppColors.onErrorContainer, dot: AppColors.error)
    }
    return ToneColors(container: AppColors.surfaceVariant, content: AppColors.onSurfaceVariant, dot: AppColors.outline)
}

// MARK: - Shared pieces

/// The time now, split for display, in the device's 12/24-hour setting and language.
private struct ClockParts {
    let date: Date

    var time: String { date.formatted(.dateTime.hour().minute()) }
    var seconds: String { String(format: ":%02d", Calendar.current.component(.second, from: date)) }
    var day: String { date.formatted(.dateTime.weekday(.abbreviated).day().month(.abbreviated)) }
    var hour: Int { Calendar.current.component(.hour, from: date) }
}

private func dateAndOffice(_ state: HomeState, _ clock: ClockParts) -> String {
    guard let office = state.officeName else { return clock.day }
    return "\(clock.day) · \(office)"
}

/// "In office since 13:36" in a pill; VoiceOver reads it when it changes.
private struct StatusChip: View {
    let state: HomeState

    var body: some View {
        let colors = chipColors(state.statusTone)
        HStack(spacing: 8) {
            Circle().fill(colors.dot).frame(width: 8, height: 8)
            Text(state.statusTitle.localized).font(.subheadline.weight(.medium))
        }
        .foregroundColor(colors.content)
        .padding(.horizontal, 14)
        .padding(.vertical, 8)
        .background(Capsule().fill(colors.container))
        .accessibilityElement(children: .combine)
        .accessibilityAddTraits(.updatesFrequently)
    }
}

/// The main button, as decided by the shared state. Green when Attend is ready.
private struct HomePrimaryButton: View {
    let state: HomeState
    let perform: (HomeAction) -> Void
    var height: CGFloat = 56
    /// White with green text, for the green status card.
    var onStrongCard = false
    var fullWidth = true

    var body: some View {
        Button { perform(state.primaryAction) } label: {
            ZStack {
                if state.isBusy {
                    ProgressView().tint(foreground)
                } else {
                    Text(state.primaryActionLabel.localized).font(.headline)
                }
            }
            .frame(maxWidth: fullWidth ? .infinity : nil, minHeight: height)
            .padding(.horizontal, fullWidth ? 0 : 28)
            .foregroundColor(foreground)
            .background(Capsule().fill(background))
        }
        .disabled(!state.primaryActionEnabled)
    }

    private var foreground: Color {
        if !state.primaryActionEnabled { return AppColors.onSurface.opacity(0.38) }
        if onStrongCard { return AppColors.readyGreenBottom }
        return state.isReadyToCheckIn ? .white : AppColors.onPrimary
    }

    private var background: Color {
        if !state.primaryActionEnabled { return AppColors.onSurface.opacity(0.12) }
        if onStrongCard { return .white }
        return state.isReadyToCheckIn ? AppColors.readyGreenTop : AppColors.primary
    }
}

/// A small figure with its label, e.g. "Away · 1h 05m".
struct StatTileView: View {
    let label: LocalizedStringKey
    let value: String
    var valueColor: Color = AppColors.onSurface
    var centered = false

    var body: some View {
        VStack(alignment: centered ? .center : .leading, spacing: 2) {
            Text(label).font(.caption).foregroundColor(AppColors.onSurfaceVariant).lineLimit(1)
            Text(value).font(.headline).foregroundColor(valueColor).lineLimit(1)
        }
        .frame(maxWidth: .infinity, alignment: centered ? .center : .leading)
        .padding(.horizontal, 12)
        .padding(.vertical, 10)
        .background(RoundedRectangle(cornerRadius: 14).fill(AppColors.background))
        .accessibilityElement(children: .combine)
    }
}

/// Why time away isn't counted, with a button to allow "Always" location when that's the fix.
struct TrackingNoticeView: View {
    let notice: UiText
    let showAllow: Bool
    let onAllow: () -> Void

    var body: some View {
        HStack(spacing: 8) {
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

// MARK: - A · Status card

/// A big status card with the clock and the main button, then today's time and recent days.
struct StatusHeroHome: View {
    let state: HomeState
    let actions: HomeActions

    var body: some View {
        TimelineView(.periodic(from: .now, by: 1)) { context in
            let clock = ClockParts(date: context.date)
            ScrollView {
                VStack(spacing: 16) {
                    header(clock)
                    StatusHeroCard(state: state, clock: clock, perform: actions.perform)
                    if let timeline = state.timeline {
                        TodayTimelineCard(
                            timeline: timeline,
                            notice: state.trackingNotice,
                            showAllow: state.needsBackgroundLocation,
                            onOpen: actions.openTimeline,
                            onAllow: actions.allowBackgroundLocation
                        )
                    }
                    recent
                }
                .padding(16)
            }
        }
    }

    private func header(_ clock: ClockParts) -> some View {
        let firstName = state.userName.split(separator: " ").first.map(String.init) ?? state.userName
        let greeting: String
        if clock.hour < 12 {
            greeting = String(localized: "Good morning, \(firstName)")
        } else if clock.hour < 17 {
            greeting = String(localized: "Good afternoon, \(firstName)")
        } else {
            greeting = String(localized: "Good evening, \(firstName)")
        }
        return HStack(spacing: 12) {
            AccountAvatarView(initials: state.initials)
            VStack(alignment: .leading, spacing: 2) {
                Text(greeting).font(.headline).foregroundColor(AppColors.onSurface)
                Text(dateAndOffice(state, clock)).font(.subheadline).foregroundColor(AppColors.onSurfaceVariant)
            }
            Spacer()
            Button(action: actions.openProfile) {
                Image(systemName: "gearshape").font(.title3).foregroundColor(AppColors.onSurfaceVariant).frame(width: 44, height: 44)
            }
            .accessibilityLabel("Open profile")
        }
    }

    private var recent: some View {
        VStack(alignment: .leading, spacing: 4) {
            HStack {
                Text("Recent").font(.headline).foregroundColor(AppColors.onSurface).accessibilityAddTraits(.isHeader)
                Spacer()
                Button("See all", action: actions.openHistory).foregroundColor(AppColors.primary)
            }
            if state.recentRecords.isEmpty {
                Text("No check-ins yet.").font(.subheadline).foregroundColor(AppColors.onSurfaceVariant).padding(.vertical, 8)
            } else {
                ForEach(Array(state.recentRecords.prefix(3).enumerated()), id: \.element.id) { index, record in
                    if index > 0 { Divider() }
                    AttendanceRecordRowView(record: record)
                }
            }
        }
    }
}

/// Status, live clock, progress through the office day and the main button. Glows when ready.
private struct StatusHeroCard: View {
    let state: HomeState
    let clock: ClockParts
    let perform: (HomeAction) -> Void
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var glowing = false

    private var tone: StatusTone { state.statusTone }
    private var strong: Bool { tone == StatusTone.ready || tone == StatusTone.inOffice }
    private var ready: Bool { tone == StatusTone.ready }

    var body: some View {
        let colors = heroColors(tone)
        VStack(alignment: .leading, spacing: 14) {
            HStack(spacing: 8) {
                if tone == StatusTone.problem {
                    Image(systemName: "exclamationmark.triangle.fill").foregroundColor(colors.dot)
                } else {
                    Circle().fill(colors.dot).frame(width: 8, height: 8)
                }
                Text(state.statusTitle.localized).font(.subheadline.weight(.medium))
            }
            .padding(.horizontal, 12)
            .padding(.vertical, 6)
            .background(Capsule().fill(strong ? Color.white.opacity(0.16) : AppColors.background.opacity(0.7)))
            .accessibilityElement(children: .combine)
            .accessibilityAddTraits(.updatesFrequently)

            HStack(alignment: .lastTextBaseline, spacing: 4) {
                Text(clock.time).font(.system(size: 64, weight: .medium)).minimumScaleFactor(0.6).lineLimit(1)
                Text(clock.seconds).font(.title3).opacity(0.8)
            }
            .accessibilityElement(children: .ignore)
            .accessibilityLabel(clock.time)

            if let timeline = state.timeline {
                VStack(alignment: .leading, spacing: 6) {
                    HStack {
                        Text("\(timeline.inOfficeTotal.localized) in office")
                        Spacer()
                        Text(timeline.workdayLength.localized).opacity(0.85)
                    }
                    .font(.footnote)
                    GeometryReader { geo in
                        ZStack(alignment: .leading) {
                            Capsule().fill(colors.content.opacity(0.2))
                            Capsule().fill(colors.dot).frame(width: geo.size.width * CGFloat(timeline.workdayProgress))
                        }
                    }
                    .frame(height: 8)
                    .accessibilityHidden(true)
                    if let detail = state.statusDetail {
                        Text(detail.localized).font(.caption).opacity(0.85)
                    }
                }
            } else if let detail = state.statusDetail {
                Text(detail.localized).font(.subheadline).opacity(0.85)
            }

            HomePrimaryButton(state: state, perform: perform, height: 52, onStrongCard: strong)
        }
        .foregroundColor(colors.content)
        .padding(20)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(
            RoundedRectangle(cornerRadius: 24).fill(
                ready
                    ? AnyShapeStyle(LinearGradient(colors: [AppColors.readyGreenTop, AppColors.readyGreenBottom], startPoint: .top, endPoint: .bottom))
                    : AnyShapeStyle(colors.container)
            )
        )
        .shadow(color: ready ? AppColors.readyGlow.opacity(glowing ? 0.85 : 0.35) : .clear, radius: glowing ? 22 : 8)
        .animation(.easeInOut(duration: 0.3), value: ready)
        .onAppear { updateGlow() }
        .onChange(of: ready) { isReady in
            updateGlow()
            if isReady {
                UIAccessibility.post(notification: .announcement, argument: String(localized: "Identity confirmed. Attend is ready."))
            }
        }
        .onChange(of: reduceMotion) { _ in updateGlow() }
    }

    /// Pulses the green halo while ready; a steady glow when Reduce Motion is on.
    private func updateGlow() {
        guard ready, !reduceMotion else {
            glowing = ready
            return
        }
        glowing = false
        withAnimation(.easeInOut(duration: 1.2).repeatForever(autoreverses: true)) { glowing = true }
    }
}

// MARK: - B · Workday ring

/// The office day as a ring, today's totals, and the main button at the bottom.
struct WorkdayRingHome: View {
    let state: HomeState
    let actions: HomeActions

    var body: some View {
        TimelineView(.periodic(from: .now, by: 1)) { context in
            let clock = ClockParts(date: context.date)
            ScrollView {
                VStack(spacing: 0) {
                    HStack(spacing: 12) {
                        Button(action: actions.openProfile) {
                            HStack(spacing: 12) {
                                AccountAvatarView(initials: state.initials)
                                VStack(alignment: .leading, spacing: 2) {
                                    Text(state.userName).font(.headline).foregroundColor(AppColors.onSurface)
                                    Text(dateAndOffice(state, clock)).font(.subheadline).foregroundColor(AppColors.onSurfaceVariant)
                                }
                            }
                        }
                        .buttonStyle(.plain)
                        .accessibilityHint("Opens your profile")
                        Spacer()
                        Button(action: actions.openHistory) {
                            Image(systemName: "clock.arrow.circlepath")
                                .foregroundColor(AppColors.onSurfaceVariant)
                                .frame(width: 44, height: 44)
                                .background(Circle().fill(AppColors.card))
                        }
                        .accessibilityLabel("Attendance history")
                    }
                    StatusChip(state: state).padding(.top, 24)
                    WorkdayRingView(state: state, clock: clock).padding(.top, 16)
                    if let timeline = state.timeline {
                        TimelineLegendView().padding(.top, 8)
                        HStack(spacing: 8) {
                            StatTileView(label: "Checked in", value: timeline.entries.first?.time.localized ?? "", centered: true)
                            StatTileView(label: "Away", value: timeline.awayTotal.localized, valueColor: AppColors.away, centered: true)
                            StatTileView(label: "Day ends", value: timeline.dayEnds.localized, centered: true)
                        }
                        .padding(.top, 20)
                        Button(action: actions.openTimeline) {
                            Label("View today's timeline", systemImage: "chevron.right")
                                .labelStyle(TrailingIconLabelStyle())
                                .font(.subheadline.weight(.medium))
                                .foregroundColor(AppColors.primary)
                                .padding(12)
                        }
                        if let notice = state.trackingNotice {
                            TrackingNoticeView(notice: notice, showAllow: state.needsBackgroundLocation, onAllow: actions.allowBackgroundLocation)
                        }
                    }
                }
                .padding(16)
            }
        }
    }
}

/// The office day as a ring: green in the office, striped away, a dot for now. Before check-in:
/// an empty ring with the clock in the middle.
private struct WorkdayRingView: View {
    let state: HomeState
    let clock: ClockParts
    private let lineWidth: CGFloat = 18

    var body: some View {
        let timeline = state.timeline
        VStack(spacing: 4) {
            if let timeline {
                Text("\(timeline.rangeEnd.localized) | \(timeline.rangeStart.localized)")
                    .font(.caption2)
                    .foregroundColor(AppColors.onSurfaceVariant)
            }
            ZStack {
                Circle().stroke(AppColors.surfaceVariant, lineWidth: lineWidth)
                if let timeline {
                    ForEach(Array(timeline.segments.enumerated()), id: \.offset) { _, segment in
                        let start = CGFloat(segment.startFraction)
                        let end = CGFloat(segment.endFraction)
                        if segment.inOffice {
                            Circle().trim(from: start, to: end)
                                .stroke(AppColors.inOffice, lineWidth: lineWidth)
                                .rotationEffect(.degrees(-90))
                        } else {
                            Circle().trim(from: start, to: end)
                                .stroke(AppColors.away.opacity(0.25), lineWidth: lineWidth)
                                .rotationEffect(.degrees(-90))
                            Circle().trim(from: start, to: end)
                                .stroke(AppColors.away, style: StrokeStyle(lineWidth: lineWidth, dash: [2, 4]))
                                .rotationEffect(.degrees(-90))
                        }
                    }
                    if let now = timeline.markers.first(where: { $0.kind == TimelineMarkerKind.now }) {
                        GeometryReader { geo in
                            let radius = (min(geo.size.width, geo.size.height)) / 2
                            let angle = Angle.degrees(-90 + Double(now.fraction) * 360).radians
                            let center = CGPoint(x: geo.size.width / 2 + radius * CGFloat(cos(angle)),
                                                 y: geo.size.height / 2 + radius * CGFloat(sin(angle)))
                            ZStack {
                                Circle().fill(AppColors.background).frame(width: 22, height: 22)
                                Circle().fill(AppColors.primary).frame(width: 14, height: 14)
                            }
                            .position(center)
                        }
                    }
                }
                VStack(spacing: 2) {
                    if let timeline {
                        Text("In office today").font(.subheadline).foregroundColor(AppColors.onSurfaceVariant)
                        Text(timeline.inOfficeTotal.localized).font(.system(size: 40, weight: .medium)).foregroundColor(AppColors.onSurface)
                        Text("It's \(clock.time)").font(.subheadline).foregroundColor(AppColors.onSurfaceVariant)
                    } else {
                        Text(clock.time).font(.system(size: 48, weight: .medium)).foregroundColor(AppColors.onSurface)
                        Text("Not checked in").font(.subheadline).foregroundColor(AppColors.onSurfaceVariant)
                    }
                }
            }
            .padding(lineWidth / 2)
            .frame(width: 280, height: 280)
            .accessibilityElement(children: .combine)
            .accessibilityLabel(timeline?.totals.localized ?? clock.time)
            if timeline == nil, let detail = state.statusDetail {
                Text(detail.localized)
                    .font(.subheadline)
                    .foregroundColor(AppColors.onSurfaceVariant)
                    .multilineTextAlignment(.center)
                    .padding(.top, 8)
            }
        }
    }
}

/// Bottom of the ring layout: the office, and the main button within thumb reach.
struct WorkdayRingBottomBar: View {
    let state: HomeState
    let perform: (HomeAction) -> Void

    var body: some View {
        VStack(spacing: 10) {
            if let office = state.officeName {
                HStack(spacing: 6) {
                    Image(systemName: "mappin.and.ellipse").foregroundColor(chipColors(state.statusTone).dot)
                    Text(office).foregroundColor(AppColors.onSurfaceVariant)
                }
                .font(.footnote)
            }
            HomePrimaryButton(state: state, perform: perform)
        }
        .padding(.horizontal, 16)
        .padding(.top, 12)
        .padding(.bottom, 8)
        .background(AppColors.background)
    }
}

// MARK: - C · Timeline first

/// Today's timeline up front, with the main button in a bar at the bottom.
struct TimelineFirstHome: View {
    let state: HomeState
    let actions: HomeActions

    var body: some View {
        TimelineView(.periodic(from: .now, by: 1)) { context in
            let clock = ClockParts(date: context.date)
            ScrollView {
                VStack(alignment: .leading, spacing: 16) {
                    HStack {
                        VStack(alignment: .leading, spacing: 2) {
                            Text(dateAndOffice(state, clock)).font(.subheadline).foregroundColor(AppColors.onSurfaceVariant)
                            Text("Today").font(.largeTitle.weight(.medium)).foregroundColor(AppColors.onSurface).accessibilityAddTraits(.isHeader)
                        }
                        Spacer()
                        Button(action: actions.openProfile) {
                            AccountAvatarView(initials: state.initials)
                        }
                        .accessibilityLabel("Open profile")
                    }
                    if let timeline = state.timeline {
                        HStack(spacing: 8) {
                            StatTileView(label: "In office", value: timeline.inOfficeTotal.localized, valueColor: AppColors.inOffice)
                            StatTileView(label: "Away", value: timeline.awayTotal.localized, valueColor: AppColors.away)
                            StatTileView(label: "Day ends", value: timeline.dayEnds.localized)
                        }
                        DayTimelineBarView(timeline: timeline)
                        Button(action: actions.openTimeline) {
                            DayTimelineListView(entries: timeline.entries)
                                .padding(16)
                                .cardBackground()
                        }
                        .buttonStyle(.plain)
                        .accessibilityHint("Opens today's timeline")
                        if let notice = state.trackingNotice {
                            TrackingNoticeView(notice: notice, showAllow: state.needsBackgroundLocation, onAllow: actions.allowBackgroundLocation)
                        }
                    } else {
                        VStack(spacing: 8) {
                            Text(clock.time).font(.system(size: 40, weight: .medium)).foregroundColor(AppColors.onSurface)
                            Text("Check in to see today's timeline.")
                                .font(.subheadline)
                                .foregroundColor(AppColors.onSurfaceVariant)
                                .multilineTextAlignment(.center)
                        }
                        .frame(maxWidth: .infinity)
                        .padding(24)
                        .cardBackground()
                    }
                    Button(action: actions.openHistory) {
                        Label("Attendance history", systemImage: "chevron.right")
                            .labelStyle(TrailingIconLabelStyle())
                            .font(.subheadline.weight(.medium))
                            .foregroundColor(AppColors.primary)
                    }
                }
                .padding(16)
            }
        }
    }
}

/// Bottom of the timeline layout: the status in a line, and the main button beside it.
struct TimelineFirstBottomBar: View {
    let state: HomeState
    let perform: (HomeAction) -> Void

    var body: some View {
        let colors = chipColors(state.statusTone)
        VStack(spacing: 0) {
            Divider()
            HStack(spacing: 12) {
                VStack(alignment: .leading, spacing: 2) {
                    HStack(spacing: 6) {
                        Circle().fill(colors.dot).frame(width: 8, height: 8)
                        Text(state.statusTitle.localized).font(.subheadline.weight(.medium)).foregroundColor(AppColors.onSurface).lineLimit(2)
                    }
                    .accessibilityElement(children: .combine)
                    .accessibilityAddTraits(.updatesFrequently)
                    if let detail = state.statusDetail {
                        Text(detail.localized).font(.caption).foregroundColor(AppColors.onSurfaceVariant).lineLimit(2)
                    }
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                HomePrimaryButton(state: state, perform: perform, height: 52, fullWidth: false)
            }
            .padding(.horizontal, 16)
            .padding(.top, 12)
            .padding(.bottom, 8)
        }
        .background(AppColors.background)
    }
}

/// A label with its icon after the text, like "View today's timeline ›".
struct TrailingIconLabelStyle: LabelStyle {
    func makeBody(configuration: Configuration) -> some View {
        HStack(spacing: 4) {
            configuration.title
            configuration.icon.font(.caption.weight(.semibold))
        }
    }
}
