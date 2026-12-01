import SwiftUI
import shared

/// Account details plus Settings (office, appearance, Home layout) and sign-out.
struct ProfileView: View {
    let onOpenOfficePicker: () -> Void
    @StateObject private var model = ProfileModel()
    // Only for the Office row's current choice; the office belongs to the attendance feature
    @StateObject private var office = OfficePickerModel()
    @State private var confirmSignOut = false

    var body: some View {
        List {
            Section {
                VStack(spacing: 6) {
                    AccountAvatarView(initials: model.state.initials, size: 88)
                    Text(model.state.userName).font(.title2.bold()).foregroundColor(AppColors.onSurface)
                    Text(model.state.email).font(.subheadline).foregroundColor(AppColors.onSurfaceVariant)
                    Text("@\(model.state.username)").font(.footnote).foregroundColor(AppColors.onSurfaceVariant)
                }
                .frame(maxWidth: .infinity)
                .listRowBackground(Color.clear)
            }

            Section {
                Button(action: onOpenOfficePicker) {
                    HStack {
                        Label("Office", systemImage: "mappin.and.ellipse").foregroundColor(AppColors.onSurface)
                        Spacer()
                        Text(office.state.selectedOfficeName ?? String(localized: "Not chosen")).foregroundColor(AppColors.onSurfaceVariant)
                        Image(systemName: "chevron.right").font(.footnote).foregroundColor(AppColors.onSurfaceVariant)
                    }
                }
                .accessibilityHint("Choose the office you check in at")
            } header: {
                Text("Settings · Office")
            }

            Section {
                ForEach(model.state.themeOptions, id: \.mode) { option in
                    Button {
                        model.selectTheme(option.mode)
                    } label: {
                        HStack {
                            Text(option.label.localized).foregroundColor(AppColors.onSurface)
                            Spacer()
                            if option.selected {
                                Image(systemName: "checkmark").foregroundColor(AppColors.primary)
                            }
                        }
                    }
                    .accessibilityAddTraits(option.selected ? .isSelected : [])
                }
            } header: {
                Text("Settings · Appearance")
            }

            Section {
                ForEach(model.state.layoutOptions, id: \.layout) { option in
                    Button {
                        model.selectHomeLayout(option.layout)
                    } label: {
                        HStack {
                            VStack(alignment: .leading, spacing: 2) {
                                Text(option.label.localized).foregroundColor(AppColors.onSurface)
                                Text(option.description_.localized).font(.footnote).foregroundColor(AppColors.onSurfaceVariant)
                            }
                            Spacer()
                            if option.selected {
                                Image(systemName: "checkmark").foregroundColor(AppColors.primary)
                            }
                        }
                    }
                    .accessibilityAddTraits(option.selected ? .isSelected : [])
                }
            } header: {
                Text("Home layout")
            }

            Section {
                Button(role: .destructive) {
                    confirmSignOut = true
                } label: {
                    Label("Sign out", systemImage: "rectangle.portrait.and.arrow.right")
                }
            }
        }
        .scrollContentBackground(.hidden)
        .background(AppColors.background.ignoresSafeArea())
        .navigationTitle("Profile")
        .navigationBarTitleDisplayMode(.inline)
        .confirmationDialog("Sign out?", isPresented: $confirmSignOut, titleVisibility: .visible) {
            Button("Sign out", role: .destructive, action: model.signOut)
            Button("Cancel", role: .cancel) {}
        } message: {
            Text("You'll need to sign in again to record attendance.")
        }
    }
}
