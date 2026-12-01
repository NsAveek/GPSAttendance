import SwiftUI
import shared

enum SignedOutRoute: Hashable {
    case registration
}

enum SignedInRoute: Hashable {
    case profile
    case history
    case officePicker
    case timeline
}

/// App root: applies the chosen theme and shows the signed-out or signed-in stack, decided by
/// the shared session. Signing in or out swaps the whole stack, as on Android.
struct RootView: View {
    @StateObject private var app = AppModel()

    var body: some View {
        Group {
            if app.state.isSignedIn {
                SignedInRoot(homeLayout: app.state.homeLayout)
            } else {
                SignedOutRoot()
            }
        }
        .tint(AppColors.primary)
        .preferredColorScheme(app.colorScheme)
    }
}

private struct SignedOutRoot: View {
    var body: some View {
        NavigationStack {
            LoginView()
                .navigationDestination(for: SignedOutRoute.self) { route in
                    switch route {
                    case .registration: RegistrationView()
                    }
                }
        }
    }
}

private struct SignedInRoot: View {
    let homeLayout: HomeLayout
    @State private var path: [SignedInRoute] = []

    var body: some View {
        NavigationStack(path: $path) {
            HomeView(
                homeLayout: homeLayout,
                onOpenProfile: { path.append(.profile) },
                onOpenHistory: { path.append(.history) },
                onChooseOffice: { path.append(.officePicker) },
                onOpenTimeline: { path.append(.timeline) }
            )
            .navigationDestination(for: SignedInRoute.self) { route in
                switch route {
                case .profile: ProfileView(onOpenOfficePicker: { path.append(.officePicker) })
                case .history: HistoryView()
                case .officePicker: OfficePickerView()
                case .timeline: DayTimelineView()
                }
            }
        }
    }
}
