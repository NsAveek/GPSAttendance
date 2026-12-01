import SwiftUI
import shared

/// Sign-in: a brand panel at the top and the form on a rounded sheet below it.
struct LoginView: View {
    @StateObject private var model = LoginModel()
    @State private var passwordVisible = false

    private let panelHeight: CGFloat = 260

    var body: some View {
        GeometryReader { geo in
            ScrollView {
                VStack(spacing: 0) {
                    BrandPanel()
                        .frame(height: panelHeight)
                    sheet
                        .frame(maxWidth: .infinity, minHeight: max(geo.size.height - panelHeight, 0), alignment: .top)
                        .background(AppColors.background, in: TopRoundedRectangle(radius: 28))
                }
            }
            .scrollDismissesKeyboard(.interactively)
        }
        // Brand colour behind the status bar, page colour behind the home indicator
        .background(
            VStack(spacing: 0) {
                AppColors.brandPanel
                AppColors.background
            }
            .ignoresSafeArea()
        )
        .toolbar(.hidden, for: .navigationBar)
        .messageBanner($model.message)
    }

    private var sheet: some View {
        VStack(alignment: .leading, spacing: 0) {
            Text("Welcome back")
                .font(.title2.weight(.semibold))
                .foregroundColor(AppColors.onSurface)
            Text("Sign in to record your attendance")
                .font(.subheadline)
                .foregroundColor(AppColors.onSurfaceVariant)
                .padding(.top, 6)

            VStack(spacing: 12) {
                LabeledField(label: "Username", isError: model.state.errorMessage != nil) {
                    TextField("", text: binding(\.username, model.usernameChanged))
                        .textContentType(.username)
                        .textInputAutocapitalization(.never)
                        .autocorrectionDisabled()
                        .submitLabel(.next)
                }
                LabeledField(label: "Password", isError: model.state.errorMessage != nil) {
                    Group {
                        if passwordVisible {
                            TextField("", text: binding(\.password, model.passwordChanged))
                                .textInputAutocapitalization(.never)
                                .autocorrectionDisabled()
                        } else {
                            SecureField("", text: binding(\.password, model.passwordChanged))
                        }
                    }
                    .textContentType(.password)
                    .submitLabel(.go)
                    .onSubmit(model.submit)
                } trailing: {
                    Button {
                        passwordVisible.toggle()
                    } label: {
                        Image(systemName: passwordVisible ? "eye.slash" : "eye")
                            .foregroundColor(AppColors.onSurfaceVariant)
                            .frame(width: 44, height: 44)
                    }
                    .accessibilityLabel(passwordVisible ? Text("Hide password") : Text("Show password"))
                }
            }
            .padding(.top, 22)

            if let error = model.state.errorMessage {
                Text(error.localized)
                    .font(.footnote)
                    .foregroundColor(AppColors.error)
                    .padding(.top, 8)
            }

            HStack {
                Spacer()
                Button("Forgot password?", action: model.forgotPassword)
                    .font(.subheadline.weight(.semibold))
                    .foregroundColor(AppColors.primary)
                    .frame(minHeight: 44)
            }
            .padding(.top, 4)

            PrimaryButton(
                title: "Sign in",
                isLoading: model.state.isLoading,
                isEnabled: model.state.canSubmit,
                action: model.submit
            )
            .padding(.top, 6)

            Spacer(minLength: 32)

            Divider().overlay(AppColors.surfaceVariant)
            HStack(spacing: 4) {
                Text("New user?").foregroundColor(AppColors.onSurfaceVariant)
                NavigationLink(value: SignedOutRoute.registration) {
                    Text("Register here").fontWeight(.semibold).foregroundColor(AppColors.primary)
                }
            }
            .font(.subheadline)
            .frame(minHeight: 44)
            .padding(.top, 4)

            Text("Powered by Isotop Software Inc.")
                .font(.caption)
                .foregroundColor(AppColors.outline)
        }
        .padding(.horizontal, 24)
        .padding(.top, 28)
        .padding(.bottom, 16)
    }

    /// Text binding that reads from the shared state and sends changes as intents.
    private func binding(_ keyPath: KeyPath<LoginState, String>, _ onChange: @escaping (String) -> Void) -> Binding<String> {
        Binding(get: { model.state[keyPath: keyPath] }, set: onChange)
    }
}

/// Pin mark, app name and tagline on the brand colour, with faint location rings behind.
private struct BrandPanel: View {
    private struct Ring { let radius: CGFloat; let opacity: Double }
    private static let rings = [Ring(radius: 46, opacity: 0.22), Ring(radius: 92, opacity: 0.14), Ring(radius: 140, opacity: 0.08)]

    var body: some View {
        ZStack(alignment: .topLeading) {
            GeometryReader { geo in
                let center = CGPoint(x: geo.size.width - 90, y: 96)
                ZStack {
                    ForEach(Self.rings, id: \.radius) { ring in
                        Circle()
                            .stroke(Color.white.opacity(ring.opacity), lineWidth: 1.5)
                            .frame(width: ring.radius * 2, height: ring.radius * 2)
                            .position(center)
                    }
                    Circle()
                        .fill(AppColors.onBrandPanelMuted)
                        .frame(width: 14, height: 14)
                        .position(center)
                }
            }
            .clipped()
            .accessibilityHidden(true)

            VStack(alignment: .leading, spacing: 0) {
                Image(systemName: "mappin.and.ellipse")
                    .font(.system(size: 24, weight: .medium))
                    .foregroundColor(.white)
                    .frame(width: 52, height: 52)
                    .background(Color.white.opacity(0.16), in: RoundedRectangle(cornerRadius: 16))
                    .accessibilityHidden(true)
                Text("GPS Attendance")
                    .font(.system(size: 30, weight: .semibold))
                    .foregroundColor(.white)
                    .padding(.top, 24)
                    .accessibilityAddTraits(.isHeader)
                Text("Check in the moment you reach the office.")
                    .font(.body)
                    .foregroundColor(AppColors.onBrandPanelMuted)
                    .frame(maxWidth: 260, alignment: .leading)
                    .padding(.top, 8)
            }
            .padding(.horizontal, 28)
            .padding(.top, 32)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }
}

/// Outlined field with its label inside the box, above the value.
private struct LabeledField<Field: View, Trailing: View>: View {
    let label: LocalizedStringKey
    var isError = false
    @ViewBuilder let field: () -> Field
    @ViewBuilder let trailing: () -> Trailing

    var body: some View {
        HStack(spacing: 4) {
            VStack(alignment: .leading, spacing: 2) {
                Text(label)
                    .font(.caption)
                    .foregroundColor(isError ? AppColors.error : AppColors.onSurfaceVariant)
                field()
                    .font(.body)
                    .foregroundColor(AppColors.onSurface)
                    .accessibilityLabel(Text(label))
            }
            trailing()
        }
        .padding(.leading, 16)
        .padding(.trailing, 4)
        .frame(minHeight: 60)
        .background(AppColors.background, in: RoundedRectangle(cornerRadius: 14))
        .overlay(
            RoundedRectangle(cornerRadius: 14)
                .stroke(isError ? AppColors.error : AppColors.outlineVariant, lineWidth: 1)
        )
    }
}

private extension LabeledField where Trailing == EmptyView {
    init(label: LocalizedStringKey, isError: Bool = false, @ViewBuilder field: @escaping () -> Field) {
        self.init(label: label, isError: isError, field: field, trailing: { EmptyView() })
    }
}

/// Rectangle with only the top corners rounded (UnevenRoundedRectangle needs iOS 17).
struct TopRoundedRectangle: Shape {
    let radius: CGFloat

    func path(in rect: CGRect) -> Path {
        Path(
            UIBezierPath(
                roundedRect: rect,
                byRoundingCorners: [.topLeft, .topRight],
                cornerRadii: CGSize(width: radius, height: radius)
            ).cgPath
        )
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
