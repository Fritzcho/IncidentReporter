import SwiftUI
import SwiftData

private enum AppTab: Hashable {
    case map
    case alerts
    case myPage
}

struct ContentView: View {
    @AppStorage("appLanguage") private var appLanguage: String = "en"
    @AppStorage("hasCompletedOnboarding") private var hasCompletedOnboarding: Bool = false
    @State private var selectedTab: AppTab = .map

    var body: some View {
        TabView(selection: $selectedTab) {
            IncidentMapView()
                .tabItem {
                    Label("Map", systemImage: "map.fill")
                }
                .tag(AppTab.map)

            IncidentListView()
                .tabItem {
                    Label("Alerts", systemImage: "list.bullet.rectangle.portrait")
                }
                .tag(AppTab.alerts)

            MyPageView()
                .tabItem {
                    Label("My Page", systemImage: "person.crop.circle")
                }
                .tag(AppTab.myPage)
        }
        .environment(\.locale, Locale(identifier: appLanguage))
        .fullScreenCover(
            isPresented: Binding(
                get: { !hasCompletedOnboarding },
                set: { if !$0 { hasCompletedOnboarding = true } }
            )
        ) {
            OnboardingView(
                isReplay: false,
                onComplete: {
                    hasCompletedOnboarding = true
                },
                onOpenMyPage: {
                    selectedTab = .myPage
                }
            )
        }
    }
}

#Preview {
    ContentView()
        .modelContainer(for: Incident.self, inMemory: true)
}
