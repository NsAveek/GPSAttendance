import SwiftUI
import shared

/// Circle with the user's initials. Decorative: the name is always shown next to it.
struct AccountAvatarView: View {
    let initials: String
    var size: CGFloat = 48

    var body: some View {
        Text(initials)
            .font(.system(size: size * 0.38, weight: .bold))
            .foregroundColor(AppColors.onPrimaryContainer)
            .frame(width: size, height: size)
            .background(Circle().fill(AppColors.primaryContainer))
            .accessibilityHidden(true)
    }
}

struct AttendanceRecordRowView: View {
    let record: AttendanceRecordUi

    var body: some View {
        HStack(spacing: 16) {
            Image(systemName: "checkmark.circle.fill")
                .foregroundColor(AppColors.primary)
                .accessibilityHidden(true)
            VStack(alignment: .leading, spacing: 2) {
                Text(record.dateLabel.localized).font(.body).foregroundColor(AppColors.onSurface)
                Text("\(record.officeName) · \(record.distanceLabel.localized)")
                    .font(.subheadline)
                    .foregroundColor(AppColors.onSurfaceVariant)
            }
            Spacer()
            Text(record.timeLabel.localized).font(.headline).foregroundColor(AppColors.onSurface)
        }
        .padding(.vertical, 8)
        .accessibilityElement(children: .combine)
    }
}

/// Full-width filled button in the brand colour, with a loading state.
struct PrimaryButton: View {
    let title: String
    var isLoading = false
    var isEnabled = true
    /// White button with green text, for use on the green "ready" card
    var onGreen = false
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            ZStack {
                if isLoading {
                    ProgressView().tint(onGreen ? AppColors.readyGreenBottom : AppColors.onPrimary)
                } else {
                    Text(title).font(.headline)
                }
            }
            .frame(maxWidth: .infinity, minHeight: 52)
            .foregroundColor(foreground)
            .background(RoundedRectangle(cornerRadius: 26).fill(background))
        }
        .disabled(!isEnabled || isLoading)
    }

    private var foreground: Color {
        if !isEnabled { return AppColors.onSurface.opacity(0.38) }
        return onGreen ? AppColors.readyGreenBottom : AppColors.onPrimary
    }

    private var background: Color {
        if !isEnabled { return AppColors.onSurface.opacity(0.12) }
        return onGreen ? .white : AppColors.primary
    }
}

/// Bottom message that hides itself after a few seconds (like an Android snackbar).
struct MessageBanner: ViewModifier {
    @Binding var message: String?

    func body(content: Content) -> some View {
        content
            .overlay(alignment: .bottom) {
                if let message {
                    Text(message)
                        .font(.subheadline)
                        .foregroundColor(AppColors.inverseOnSurface)
                        .padding(.horizontal, 16)
                        .padding(.vertical, 12)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .background(RoundedRectangle(cornerRadius: 8).fill(AppColors.inverseSurface))
                        .padding(16)
                        .transition(.move(edge: .bottom).combined(with: .opacity))
                        .task(id: message) {
                            try? await Task.sleep(nanoseconds: 3_000_000_000)
                            self.message = nil
                        }
                        .accessibilityAddTraits(.updatesFrequently)
                }
            }
            .animation(.easeInOut(duration: 0.2), value: message)
    }
}

extension View {
    func messageBanner(_ message: Binding<String?>) -> some View {
        modifier(MessageBanner(message: message))
    }

    func cardBackground() -> some View {
        background(RoundedRectangle(cornerRadius: 16).fill(AppColors.card))
    }
}

/// Text field with an icon and an outlined, rounded border.
struct OutlinedField<Field: View>: View {
    let systemImage: String
    var isError = false
    @ViewBuilder let field: () -> Field

    var body: some View {
        HStack(spacing: 12) {
            Image(systemName: systemImage)
                .foregroundColor(AppColors.onSurfaceVariant)
                .accessibilityHidden(true)
            field()
        }
        .padding(14)
        .overlay(
            RoundedRectangle(cornerRadius: 10)
                .stroke(isError ? AppColors.error : AppColors.outline, lineWidth: 1)
        )
    }
}
