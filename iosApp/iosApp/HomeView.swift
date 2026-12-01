import SwiftUI
import shared

/// Home in the layout chosen in Profile › Settings. The ring and timeline layouts keep the main
/// button in a bar at the bottom.
struct HomeView: View {
    let homeLayout: HomeLayout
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
        content
        .background(AppColors.background.ignoresSafeArea())
        .toolbar(.hidden, for: .navigationBar)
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

    private var actions: HomeActions {
        HomeActions(
            perform: perform,
            openProfile: onOpenProfile,
            openHistory: onOpenHistory,
            openTimeline: onOpenTimeline,
            allowBackgroundLocation: { model.explainBackgroundLocation = true }
        )
    }

    @ViewBuilder
    private var content: some View {
        if homeLayout == HomeLayout.workdayRing {
            WorkdayRingHome(state: model.state, actions: actions)
                .safeAreaInset(edge: .bottom) { WorkdayRingBottomBar(state: model.state, perform: perform) }
        } else if homeLayout == HomeLayout.timelineFirst {
            TimelineFirstHome(state: model.state, actions: actions)
                .safeAreaInset(edge: .bottom) { TimelineFirstBottomBar(state: model.state, perform: perform) }
        } else {
            StatusHeroHome(state: model.state, actions: actions)
        }
    }
}
