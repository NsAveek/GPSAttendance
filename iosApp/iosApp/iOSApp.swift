import SwiftUI
import shared

@main
struct iOSApp: App {
	init() {
		// Start Koin with the shared modules before any screen is created
		#if DEBUG
		let networkLogs = true
		#else
		let networkLogs = false
		#endif
		// The Simulator marks every location as simulated; accept them only there
		#if targetEnvironment(simulator)
		let allowSimulatedLocation = true
		#else
		let allowSimulatedLocation = false
		#endif
		KoinIosKt.doInitKoinIos(enableNetworkLogs: networkLogs, allowSimulatedLocation: allowSimulatedLocation)
	}

	var body: some Scene {
		WindowGroup {
			RootView()
		}
	}
}
