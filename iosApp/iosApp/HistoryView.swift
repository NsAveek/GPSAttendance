import SwiftUI
import shared

struct HistoryView: View {
    @StateObject private var model = HistoryModel()

    var body: some View {
        Group {
            if model.state.isEmpty {
                Text("No check-ins yet. Tap Attend on Home when you're at the office.")
                    .font(.body)
                    .foregroundColor(AppColors.onSurfaceVariant)
                    .multilineTextAlignment(.center)
                    .padding(32)
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
            } else {
                List(model.state.records, id: \.id) { record in
                    AttendanceRecordRowView(record: record)
                }
                .listStyle(.plain)
                .scrollContentBackground(.hidden)
            }
        }
        .background(AppColors.background.ignoresSafeArea())
        .navigationTitle("Attendance history")
        .navigationBarTitleDisplayMode(.inline)
    }
}
