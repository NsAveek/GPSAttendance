import SwiftUI
import shared

/// Account details plus Settings (appearance) and sign-out.
struct ProfileView: View {
    @StateObject private var model = ProfileModel()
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
                ForEach(model.state.themeOptions, id: \.label) { option in
                    Button {
                        model.selectTheme(option.mode)
                    } label: {
                        HStack {
                            Text(option.label).foregroundColor(AppColors.onSurface)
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
                ForEach(model.state.clockOptions, id: \.label) { option in
                    Button {
                        model.selectClockStyle(option.style)
                    } label: {
                        HStack {
                            Text(option.label).foregroundColor(AppColors.onSurface)
                            Spacer()
                            if option.selected {
                                Image(systemName: "checkmark").foregroundColor(AppColors.primary)
                            }
                        }
                    }
                    .accessibilityAddTraits(option.selected ? .isSelected : [])
                }
            } header: {
                Text("Home clock")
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
