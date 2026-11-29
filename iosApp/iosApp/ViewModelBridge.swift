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
            if let effect = effect as? LoginEffectShowMessage { self?.message = effect.message }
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
    private let viewModel: HomeViewModel
    private var subscriptions: [FlowSubscription] = []

    init() {
        let viewModel = ViewModels.shared.home()
        self.viewModel = viewModel
        state = viewModel.currentState
        subscriptions.append(viewModel.observeState { [weak self] state in self?.state = state })
        subscriptions.append(viewModel.observeEffects { [weak self] effect in
            if let effect = effect as? HomeEffectShowMessage {
                self?.message = effect.message
            } else if effect is HomeEffectPromptEnableLocationServices {
                self?.askToEnableLocation = true
            }
        })
    }

    func checkIn() { viewModel.onIntent(intent: HomeIntentCheckIn.shared) }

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
    func signOut() { viewModel.onIntent(intent: ProfileIntentSignOut.shared) }

    deinit {
        subscription?.cancel()
        viewModel.dispose()
    }
}
