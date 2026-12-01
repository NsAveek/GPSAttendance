import CoreLocation
import LocalAuthentication
import SwiftUI
import shared

// SwiftUI wrappers around the shared Kotlin ViewModels. Each one mirrors the ViewModel's
// state into @Published, forwards intents, and cancels its subscriptions when the screen goes.
// Kotlin delivers updates on the main thread.

final class AppModel: ObservableObject {
    @Published private(set) var state: AppState
    private let viewModel: AppViewModel
    private var subscription: FlowSubscription?

    init() {
        let viewModel = ViewModels.shared.app()
        self.viewModel = viewModel
        state = viewModel.currentState
        subscription = viewModel.observeState { [weak self] state in self?.state = state }
    }

    /// nil follows the device setting.
    var colorScheme: ColorScheme? {
        if state.themeMode == ThemeMode.light { return .light }
        if state.themeMode == ThemeMode.dark { return .dark }
        return nil
    }

    deinit { subscription?.cancel() }
}

final class LoginModel: ObservableObject {
    @Published private(set) var state: LoginState
    @Published var message: String?
    private let viewModel: LoginViewModel
    private var subscriptions: [FlowSubscription] = []

    init() {
        let viewModel = ViewModels.shared.login()
        self.viewModel = viewModel
        state = viewModel.currentState
        subscriptions.append(viewModel.observeState { [weak self] state in self?.state = state })
        subscriptions.append(viewModel.observeEffects { [weak self] effect in
            if let effect = effect as? LoginEffectShowMessage { self?.message = effect.message.localized }
        })
    }

    func usernameChanged(_ value: String) { viewModel.onIntent(intent: LoginIntentUsernameChanged(value: value)) }
    func passwordChanged(_ value: String) { viewModel.onIntent(intent: LoginIntentPasswordChanged(value: value)) }
    func submit() { viewModel.onIntent(intent: LoginIntentSubmit.shared) }
    func forgotPassword() { viewModel.onIntent(intent: LoginIntentForgotPassword.shared) }

    deinit {
        subscriptions.forEach { $0.cancel() }
        viewModel.dispose()
    }
}

final class HomeModel: ObservableObject {
    @Published private(set) var state: HomeState
    @Published var message: String?
    @Published var askToEnableLocation = false
    /// Explain why "Always" location is needed before asking for it.
    @Published var explainBackgroundLocation = false
    private let viewModel: HomeViewModel
    private var subscriptions: [FlowSubscription] = []
    private let authorization = AuthorizationObserver()

    init() {
        let viewModel = ViewModels.shared.home()
        self.viewModel = viewModel
        state = viewModel.currentState
        subscriptions.append(viewModel.observeState { [weak self] state in self?.state = state })
        subscriptions.append(viewModel.observeEffects { [weak self] effect in
            if let effect = effect as? HomeEffectShowMessage {
                self?.message = effect.message.localized
            } else if effect is HomeEffectPromptEnableLocationServices {
                self?.askToEnableLocation = true
            } else if effect is HomeEffectRequestIdentityVerification {
                self?.verifyIdentity()
            } else if effect is HomeEffectExplainBackgroundLocation {
                self?.explainBackgroundLocation = true
            }
        })
        // Answering the "Always" prompt changes the authorization: check tracking again
        authorization.onChange = { [weak viewModel] in viewModel?.onIntent(intent: HomeIntentRefreshTracking.shared) }
    }

    /// Asks iOS to change location access to "Always". iOS shows that prompt only once; after
    /// that the choice can only be changed in Settings.
    func requestAlwaysLocation() {
        let key = "asked_always_location"
        if authorization.manager.authorizationStatus == .authorizedWhenInUse && !UserDefaults.standard.bool(forKey: key) {
            UserDefaults.standard.set(true, forKey: key)
            authorization.manager.requestAlwaysAuthorization()
        } else if let url = URL(string: UIApplication.openSettingsURLString) {
            UIApplication.shared.open(url)
        }
    }

    /// Home is on screen: check the location (and keep checking while on the way in).
    func screenVisible() { viewModel.onIntent(intent: HomeIntentScreenVisible.shared) }
    func screenHidden() { viewModel.onIntent(intent: HomeIntentScreenHidden.shared) }

    /// After the employee confirms "Check out now?".
    func checkOut() { viewModel.onIntent(intent: HomeIntentCheckOut.shared) }

    /// Carries out the card's button, as decided by the shared state. Check-out (confirmation)
    /// and Choose office (navigation) are handled by the screen.
    func perform(_ action: HomeAction) {
        if action == HomeAction.attend {
            viewModel.onIntent(intent: HomeIntentCheckIn.shared)
        } else if action == HomeAction.verifyIdentity {
            viewModel.onIntent(intent: HomeIntentVerifyIdentity.shared)
        } else if action == HomeAction.checkAgain {
            viewModel.onIntent(intent: HomeIntentRefreshPresence.shared)
        } else if action == HomeAction.allowLocation {
            // Not asked yet: checking again shows iOS's prompt. Already answered: only Settings can change it.
            if CLLocationManager().authorizationStatus == .notDetermined {
                viewModel.onIntent(intent: HomeIntentRefreshPresence.shared)
            } else if let url = URL(string: UIApplication.openSettingsURLString) {
                UIApplication.shared.open(url)
            }
        } else if action == HomeAction.turnOnLocation {
            askToEnableLocation = true
        }
    }

    /// Face ID / Touch ID, with the device passcode as fallback.
    private func verifyIdentity() {
        let context = LAContext()
        var error: NSError?
        guard context.canEvaluatePolicy(.deviceOwnerAuthentication, error: &error) else {
            viewModel.onIntent(intent: HomeIntentIdentityNotVerified(reason: .unavailable))
            return
        }
        context.evaluatePolicy(
            .deviceOwnerAuthentication,
            localizedReason: String(localized: "Confirm it's you to record attendance at the office.")
        ) { [weak self] success, error in
            DispatchQueue.main.async {
                guard let self else { return }
                if success {
                    self.viewModel.onIntent(intent: HomeIntentIdentityVerified.shared)
                } else {
                    let code = (error as? LAError)?.code
                    let cancelled = code == .userCancel || code == .systemCancel || code == .appCancel
                    self.viewModel.onIntent(intent: HomeIntentIdentityNotVerified(reason: cancelled ? .cancelled : .failed))
                }
            }
        }
    }

    deinit {
        subscriptions.forEach { $0.cancel() }
        viewModel.dispose()
    }
}

final class HistoryModel: ObservableObject {
    @Published private(set) var state: AttendanceHistoryState
    private let viewModel: AttendanceHistoryViewModel
    private var subscription: FlowSubscription?

    init() {
        let viewModel = ViewModels.shared.history()
        self.viewModel = viewModel
        state = viewModel.currentState
        subscription = viewModel.observeState { [weak self] state in self?.state = state }
    }

    deinit {
        subscription?.cancel()
        viewModel.dispose()
    }
}

final class ProfileModel: ObservableObject {
    @Published private(set) var state: ProfileState
    private let viewModel: ProfileViewModel
    private var subscription: FlowSubscription?

    init() {
        let viewModel = ViewModels.shared.profile()
        self.viewModel = viewModel
        state = viewModel.currentState
        subscription = viewModel.observeState { [weak self] state in self?.state = state }
    }

    func selectTheme(_ mode: ThemeMode) { viewModel.onIntent(intent: ProfileIntentSelectTheme(mode: mode)) }
    func selectHomeLayout(_ layout: HomeLayout) { viewModel.onIntent(intent: ProfileIntentSelectHomeLayout(layout: layout)) }
    func signOut() { viewModel.onIntent(intent: ProfileIntentSignOut.shared) }

    deinit {
        subscription?.cancel()
        viewModel.dispose()
    }
}

final class OfficePickerModel: ObservableObject {
    @Published private(set) var state: OfficePickerState
    @Published var message: String?
    /// Set once the choice is saved, so the screen can go back.
    @Published private(set) var saved = false
    private let viewModel: OfficePickerViewModel
    private var subscriptions: [FlowSubscription] = []

    init() {
        let viewModel = ViewModels.shared.officePicker()
        self.viewModel = viewModel
        state = viewModel.currentState
        subscriptions.append(viewModel.observeState { [weak self] state in self?.state = state })
        subscriptions.append(viewModel.observeEffects { [weak self] effect in
            if effect is OfficePickerEffectOfficeSaved {
                self?.saved = true
            } else if let effect = effect as? OfficePickerEffectShowMessage {
                self?.message = effect.message.localized
            }
        })
    }

    func select(_ officeId: String) { viewModel.onIntent(intent: OfficePickerIntentSelect(officeId: officeId)) }
    func retry() { viewModel.onIntent(intent: OfficePickerIntentRetry.shared) }

    deinit {
        subscriptions.forEach { $0.cancel() }
        viewModel.dispose()
    }
}

/// Reports changes to this app's location authorization.
final class AuthorizationObserver: NSObject, CLLocationManagerDelegate {
    let manager = CLLocationManager()
    var onChange: (() -> Void)?

    override init() {
        super.init()
        manager.delegate = self
    }

    func locationManagerDidChangeAuthorization(_ manager: CLLocationManager) {
        onChange?()
    }
}

final class DayTimelineModel: ObservableObject {
    @Published private(set) var state: DayTimelineState
    private let viewModel: DayTimelineViewModel
    private var subscription: FlowSubscription?

    init() {
        let viewModel = ViewModels.shared.dayTimeline()
        self.viewModel = viewModel
        state = viewModel.currentState
        subscription = viewModel.observeState { [weak self] state in self?.state = state }
    }

    deinit {
        subscription?.cancel()
        viewModel.dispose()
    }
}
