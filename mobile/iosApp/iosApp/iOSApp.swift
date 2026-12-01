import SwiftUI

@main
struct AuraKidTrackApp: App {
    init() { AppSetup.configure() }
    var body: some Scene { WindowGroup { ContentView() } }
}
