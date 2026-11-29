import SwiftUI
import shared

/// Settings › Office: the office the employee checks in at. Goes back once the choice is saved.
struct OfficePickerView: View {
    @StateObject private var model = OfficePickerModel()
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        Group {
            if model.state.isLoading {
                ProgressView()
            } else if let error = model.state.errorMessage {
                VStack(spacing: 12) {
                    Text(error.localized).foregroundColor(AppColors.onSurface)
                    Button("Try again", action: model.retry)
                }
                .padding(32)
            } else {
                List {
                    Section {
                        ForEach(model.state.offices, id: \.id) { office in
                            Button {
                                model.select(office.id)
                            } label: {
                                HStack {
                                    VStack(alignment: .leading, spacing: 2) {
                                        Text(office.name).foregroundColor(AppColors.onSurface)
                                        Text(office.detail.localized).font(.footnote).foregroundColor(AppColors.onSurfaceVariant)
                                    }
                                    Spacer()
                                    if office.isSelected {
                                        Image(systemName: "checkmark").foregroundColor(AppColors.primary)
                                    }
                                }
                            }
                            .accessibilityAddTraits(office.isSelected ? .isSelected : [])
                        }
                    } footer: {
                        Text("Its location is saved on this phone and sent with every check-in.")
                    }
                }
                .scrollContentBackground(.hidden)
            }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(AppColors.background.ignoresSafeArea())
        .navigationTitle("Office")
        .navigationBarTitleDisplayMode(.inline)
        .messageBanner($model.message)
        .onChange(of: model.saved) { saved in
            if saved { dismiss() }
        }
    }
}
