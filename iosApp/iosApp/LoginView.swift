import SwiftUI
import shared

struct LoginView: View {
    @StateObject private var model = LoginModel()

    var body: some View {
        ScrollView {
            VStack(spacing: 14) {
                Image(systemName: "location.fill")
                    .font(.system(size: 48))
                    .foregroundColor(AppColors.primary)
                    .padding(.top, 48)
                    .accessibilityHidden(true)
                Text("GPS Attendance").font(.title.bold()).foregroundColor(AppColors.onSurface)
                Text("Sign in to record your attendance")
                    .font(.subheadline)
                    .foregroundColor(AppColors.onSurfaceVariant)

                VStack(spacing: 12) {
                    OutlinedField(systemImage: "person", isError: model.state.errorMessage != nil) {
                        TextField("Username", text: binding(\.username, model.usernameChanged))
                            .textContentType(.username)
                            .textInputAutocapitalization(.never)
                            .autocorrectionDisabled()
                    }
                    OutlinedField(systemImage: "lock", isError: model.state.errorMessage != nil) {
                        SecureField("Password", text: binding(\.password, model.passwordChanged))
                            .textContentType(.password)
                            .submitLabel(.go)
                            .onSubmit(model.submit)
                    }
                }
                .padding(.top, 16)

                if let error = model.state.errorMessage {
                    Text(error.localized)
                        .font(.footnote)
                        .foregroundColor(AppColors.error)
                        .frame(maxWidth: .infinity, alignment: .leading)
                }

                HStack {
                    Spacer()
                    Button("Forgot password?", action: model.forgotPassword)
                        .font(.subheadline.weight(.semibold))
                        .foregroundColor(AppColors.primary)
                }

                PrimaryButton(
                    title: "Sign in",
                    isLoading: model.state.isLoading,
                    isEnabled: model.state.canSubmit,
                    action: model.submit
                )

                HStack(spacing: 4) {
                    Text("New user?").foregroundColor(AppColors.onSurface)
                    NavigationLink(value: SignedOutRoute.registration) {
                        Text("Register here").fontWeight(.semibold).foregroundColor(AppColors.primary)
                    }
                }
                .font(.subheadline)

                Text("Powered by Isotop Software Inc.")
                    .font(.caption)
                    .foregroundColor(AppColors.onSurfaceVariant)
                    .padding(.top, 24)
            }
            .padding(.horizontal, 24)
        }
        .background(AppColors.background.ignoresSafeArea())
        .toolbar(.hidden, for: .navigationBar)
        .messageBanner($model.message)
    }

    /// Text binding that reads from the shared state and sends changes as intents.
    private func binding(_ keyPath: KeyPath<LoginState, String>, _ onChange: @escaping (String) -> Void) -> Binding<String> {
        Binding(get: { model.state[keyPath: keyPath] }, set: onChange)
    }
}

/// Self-registration isn't offered yet (accounts come from the administrator); same as Android.
struct RegistrationView: View {
    @Environment(\.dismiss) private var dismiss
    @State private var fullName = ""
    @State private var email = ""
    @State private var password = ""
    @State private var message: String?

    var body: some View {
        ScrollView {
            VStack(spacing: 12) {
                Text("Create account")
                    .font(.title2.bold())
                    .foregroundColor(AppColors.onSurface)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .padding(.top, 8)
                OutlinedField(systemImage: "person") { TextField("Full name", text: $fullName) }
                OutlinedField(systemImage: "envelope") {
                    TextField("Email", text: $email)
                        .keyboardType(.emailAddress)
                        .textInputAutocapitalization(.never)
                        .autocorrectionDisabled()
                }
                OutlinedField(systemImage: "lock") { SecureField("Password", text: $password) }
                PrimaryButton(title: "Register") {
                    message = String(localized: "Registration isn't available yet. Ask your administrator for an account.")
                }
                .padding(.top, 8)
                HStack(spacing: 4) {
                    Text("Already registered?").foregroundColor(AppColors.onSurface)
                    Button("Sign in") { dismiss() }.foregroundColor(AppColors.primary)
                }
                .font(.subheadline)
            }
            .padding(24)
        }
        .background(AppColors.background.ignoresSafeArea())
        .navigationTitle("Register")
        .navigationBarTitleDisplayMode(.inline)
        .messageBanner($message)
    }
}
