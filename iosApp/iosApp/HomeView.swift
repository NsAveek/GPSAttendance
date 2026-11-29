import SwiftUI
import shared

struct HomeView: View {
    let onOpenProfile: () -> Void
    let onOpenHistory: () -> Void
    @StateObject private var model = HomeModel()

    var body: some View {
        ScrollView {
            VStack(spacing: 16) {
                accountCard
                checkInCard
                recentAttendance
            }
            .padding(16)
        }
        .background(AppColors.background.ignoresSafeArea())
        .navigationTitle("GPS Attendance")
        .navigationBarTitleDisplayMode(.inline)
        .messageBanner($model.message)
        .alert("Turn on location?", isPresented: $model.askToEnableLocation) {
            Button("Yes", action: openSettings)
            Button("Not now", role: .cancel) {}
        } message: {
            // iOS doesn't let apps open the Location Services page itself, only Settings
            Text("Check-in needs your device's location. Open Settings, then go to Privacy & Security › Location Services to turn it on.")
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

    private var checkInCard: some View {
        VStack(spacing: 12) {
            Image(systemName: model.state.checkedInToday ? "checkmark.circle.fill" : "location.fill")
                .font(.system(size: 36))
                .foregroundColor(AppColors.primary)
                .accessibilityHidden(true)
            Text("Today").font(.caption.weight(.semibold)).foregroundColor(AppColors.onSurfaceVariant)
            Text(model.state.todayStatus)
                .font(.headline)
                .foregroundColor(AppColors.onSurface)
                .multilineTextAlignment(.center)
            Text(model.state.checkInHint)
                .font(.footnote)
                .foregroundColor(AppColors.onSurfaceVariant)
                .multilineTextAlignment(.center)
            PrimaryButton(
                title: model.state.checkedInToday ? "Checked in" : "Attend",
                isLoading: model.state.isCheckingIn,
                isEnabled: model.state.canCheckIn,
                action: model.checkIn
            )
        }
        .frame(maxWidth: .infinity)
        .padding(20)
        .cardBackground()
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
