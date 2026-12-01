import SwiftUI
import shared

struct HomeView: View {
    let clockStyle: ClockStyle
    let onOpenProfile: () -> Void
    let onOpenHistory: () -> Void
    let onChooseOffice: () -> Void
    let onOpenTimeline: () -> Void
    @StateObject private var model = HomeModel()
    @State private var confirmCheckOut = false
    @Environment(\.scenePhase) private var scenePhase
    // Home stays alive under a pushed Profile/History, so track whether it is really on screen
    @State private var isOnScreen = false

    var body: some View {
        ScrollView {
            VStack(spacing: 16) {
                accountCard
                HomeClockView(style: clockStyle)
                CheckInCard(state: model.state, onAction: perform)
                if let timeline = model.state.timeline {
                    TodayTimelineCard(
                        timeline: timeline,
                        notice: model.state.trackingNotice,
                        showAllow: model.state.needsBackgroundLocation,
                        onOpen: onOpenTimeline,
                        onAllow: { model.explainBackgroundLocation = true }
                    )
                }
                recentAttendance
            }
            .padding(16)
        }
        .background(AppColors.background.ignoresSafeArea())
        .navigationTitle("GPS Attendance")
        .navigationBarTitleDisplayMode(.inline)
        .messageBanner($model.message)
        // Check the location only while Home is on screen; coming back from Settings re-checks it
        .onAppear {
            isOnScreen = true
            model.screenVisible()
        }
        .onDisappear {
            isOnScreen = false
            model.screenHidden()
        }
        .onChange(of: scenePhase) { phase in
            if phase == .active, isOnScreen {
                model.screenVisible()
            } else if phase == .background {
                model.screenHidden()
            }
        }
        .alert("Turn on location?", isPresented: $model.askToEnableLocation) {
            Button("Yes", action: openSettings)
            Button("Not now", role: .cancel) {}
        } message: {
            // iOS doesn't let apps open the Location Services page itself, only Settings
            Text("Attendance needs your device's location. Open Settings, then go to Privacy & Security › Location Services to turn it on.")
        }
        .alert("Count time away?", isPresented: $model.explainBackgroundLocation) {
            Button("Continue", action: model.requestAlwaysLocation)
            Button("Not now", role: .cancel) {}
        } message: {
            Text("To record when you step out of the office and come back, change location access to \"Always\". It's only used between check-in and check-out.")
        }
        // Check-out can't be undone, so a stray tap mustn't end the day
        .confirmationDialog("Check out now?", isPresented: $confirmCheckOut, titleVisibility: .visible) {
            Button("Check out", action: model.checkOut)
            Button("Cancel", role: .cancel) {}
        } message: {
            Text("Your location is recorded with the check-out. You can check in again tomorrow.")
        }
    }

    private func perform(_ action: HomeAction) {
        if action == HomeAction.checkOut {
            confirmCheckOut = true
        } else if action == HomeAction.chooseOffice {
            onChooseOffice()
        } else {
            model.perform(action)
        }
    }

    private func openSettings() {
        guard let url = URL(string: UIApplication.openSettingsURLString) else { return }
        UIApplication.shared.open(url)
    }

    /// Account details at the top of Home; tapping opens Profile.
    private var accountCard: some View {
        Button(action: onOpenProfile) {
            HStack(spacing: 16) {
                AccountAvatarView(initials: model.state.initials)
                VStack(alignment: .leading, spacing: 2) {
                    Text(model.state.userName).font(.headline).foregroundColor(AppColors.onSurface)
                    Text(model.state.email).font(.subheadline).foregroundColor(AppColors.onSurfaceVariant)
                }
                Spacer()
                Image(systemName: "chevron.right").foregroundColor(AppColors.onSurfaceVariant)
            }
            .padding(16)
            .cardBackground()
        }
        .buttonStyle(.plain)
        .accessibilityHint("Opens your profile")
    }

    private var recentAttendance: some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack {
                Text("Recent attendance")
                    .font(.headline)
                    .foregroundColor(AppColors.onSurface)
                    .accessibilityAddTraits(.isHeader)
                Spacer()
                Button("See all", action: onOpenHistory).foregroundColor(AppColors.primary)
            }
            if model.state.recentRecords.isEmpty {
                Text("No check-ins yet.")
                    .font(.subheadline)
                    .foregroundColor(AppColors.onSurfaceVariant)
                    .padding(.vertical, 8)
            } else {
                VStack(spacing: 0) {
                    ForEach(Array(model.state.recentRecords.enumerated()), id: \.element.id) { index, record in
                        if index > 0 { Divider() }
                        AttendanceRecordRowView(record: record)
                    }
                }
                .padding(.horizontal, 16)
                .cardBackground()
            }
        }
    }
}

/// Today's check-in. Glows green once the employee is at the office and has confirmed their
/// identity; only then is Attend enabled.
private struct CheckInCard: View {
    let state: HomeState
    let onAction: (HomeAction) -> Void
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var glowing = false

    private var ready: Bool { state.isReadyToCheckIn }

    var body: some View {
        VStack(spacing: 10) {
            icon
            Text(ready ? "Identity confirmed" : "Today")
                .font(.caption.weight(.semibold))
                .foregroundColor(ready ? .white : AppColors.onSurfaceVariant)
            Text((state.checkedInToday ? state.todayStatus : state.presenceMessage).localized)
                .font(.headline)
                .foregroundColor(ready ? .white : AppColors.onSurface)
                .multilineTextAlignment(.center)
            if !state.checkedInToday && !ready, let hint = state.checkInHint {
                Text(hint.localized)
                    .font(.footnote)
                    .foregroundColor(AppColors.onSurfaceVariant)
                    .multilineTextAlignment(.center)
            }
            PrimaryButton(
                title: state.primaryActionLabel.localized,
                isLoading: state.isBusy,
                isEnabled: state.primaryActionEnabled,
                onGreen: ready
            ) {
                onAction(state.primaryAction)
            }
        }
        .frame(maxWidth: .infinity)
        .padding(20)
        .background(
            RoundedRectangle(cornerRadius: 16).fill(
                ready
                    ? AnyShapeStyle(LinearGradient(colors: [AppColors.readyGreenTop, AppColors.readyGreenBottom], startPoint: .top, endPoint: .bottom))
                    : AnyShapeStyle(AppColors.card)
            )
        )
        .shadow(color: ready ? AppColors.readyGlow.opacity(glowing ? 0.85 : 0.35) : .clear, radius: glowing ? 22 : 8)
        .animation(.easeInOut(duration: 0.3), value: ready)
        .onAppear { updateGlow() }
        .onChange(of: ready) { isReady in
            updateGlow()
            if isReady {
                UIAccessibility.post(notification: .announcement, argument: "Identity confirmed. Attend is ready.")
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

    @ViewBuilder
    private var icon: some View {
        if state.checkedInToday || ready {
            Image(systemName: "checkmark.seal.fill").font(.system(size: 36)).foregroundColor(ready ? .white : AppColors.primary)
        } else if state.presence == PresenceStatus.noOffice {
            Image(systemName: "mappin.and.ellipse").font(.system(size: 36)).foregroundColor(AppColors.primary)
        } else if state.presence == PresenceStatus.checking || state.isRefreshingPresence {
            ProgressView().controlSize(.large)
        } else if state.presence == PresenceStatus.atOffice {
            Image(systemName: "lock.fill").font(.system(size: 36)).foregroundColor(AppColors.primary)
        } else if state.presence == PresenceStatus.locationProblem {
            Image(systemName: "exclamationmark.triangle.fill").font(.system(size: 36)).foregroundColor(AppColors.error)
        } else {
            Image(systemName: "location.fill").font(.system(size: 36)).foregroundColor(AppColors.primary)
        }
    }
}
