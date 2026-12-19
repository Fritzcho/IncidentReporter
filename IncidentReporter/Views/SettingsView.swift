import SwiftUI
import SwiftData

enum AppLanguage: String, CaseIterable, Identifiable {
    case english = "en"
    case swedish = "sv"

    var id: String { rawValue }

    var displayName: String {
        switch self {
        case .english:
            return "English"
        case .swedish:
            return "Svenska"
        }
    }

    var flag: String {
        switch self {
        case .english:
            return "🇬🇧"
        case .swedish:
            return "🇸🇪"
        }
    }
}

/// Pushed settings screen inside My Page for language, quick triggers, data freshness, privacy, and app info.
struct SettingsView: View {
    @Environment(\.modelContext) private var modelContext
    @Environment(\.dismiss) private var dismiss
    @AppStorage("appLanguage") private var appLanguage: String = "en"
    @AppStorage("incidentTimeFilter") private var timeFilter: IncidentTimeFilter = .twelveHours
    @AppStorage("shakeTriggerAction") private var shakeTriggerAction: ShakeTriggerAction = .fakeCall

    @Query private var incidents: [Incident]
    @State private var store = MyPlacesStore.shared
    @State private var ignoredStore = IgnoredIncidentStore.shared
    @State private var showingClearExpiredConfirmation = false
    @State private var showingRemoveAllPlacesConfirmation = false
    @State private var isReplayingOnboarding = false
    @State private var testIncidentsLoaded = false

    private var appVersion: String {
        Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String ?? "1.3.0"
    }

    private var hasSavedPlacesOrContacts: Bool {
        store.home != nil || store.temporaryHome != nil || !store.places.isEmpty || !store.contacts.isEmpty
    }

    var body: some View {
        Form {
            Section(
                header: Text("Language"),
                footer: Text("Choose your preferred language for the interface.")
            ) {
                ForEach(AppLanguage.allCases) { language in
                    LanguageSelectionRow(
                        language: language,
                        isSelected: appLanguage == language.rawValue
                    ) {
                        appLanguage = language.rawValue
                    }
                }
            }

            Section(
                header: Text("Quick Triggers"),
                footer: Text("Assign the iPhone Action Button or Back Tap in Apple Shortcuts to 'Trigger Fake Call', 'Start Safety Timer', or 'Report Danger' for instant eyes-free access.")
            ) {
                Picker("Shake Phone Action", selection: $shakeTriggerAction) {
                    ForEach(ShakeTriggerAction.allCases) { action in
                        Label(LocalizedStringKey(action.rawValue), systemImage: action.icon)
                            .tag(action)
                    }
                }
            }

            Section(
                header: Text("Map Alerts & Freshness"),
                footer: Text("Older incidents fade automatically to keep active danger signals prominent.")
            ) {
                Picker("Default Time Window", selection: $timeFilter) {
                    ForEach(IncidentTimeFilter.allCases) { filter in
                        Text(filter.displayName).tag(filter)
                    }
                }

                Button(role: .destructive) {
                    showingClearExpiredConfirmation = true
                } label: {
                    Label("Clear Expired Alerts (> 48h)", systemImage: "trash")
                }
            }

            Section(
                header: Text("Privacy & Device Data"),
                footer: Text("Your saved places, trusted contacts, and ignored dangers stay strictly on this phone.")
            ) {
                HStack {
                    Label("Ignored Dangers", systemImage: "eye.slash")
                    Spacer()
                    Text("\(ignoredStore.keys.count)")
                        .foregroundStyle(.secondary)
                        .monospacedDigit()
                }

                if !ignoredStore.keys.isEmpty {
                    Button {
                        ignoredStore.restoreAll()
                    } label: {
                        Label("Restore All Ignored Dangers", systemImage: "arrow.uturn.backward.circle")
                    }
                }

                if hasSavedPlacesOrContacts {
                    Button(role: .destructive) {
                        showingRemoveAllPlacesConfirmation = true
                    } label: {
                        Label("Remove All Places & Contacts", systemImage: "trash.slash")
                    }
                }
            }

            #if DEBUG
            Section(
                header: Text("Developer & Demo Data"),
                footer: Text("Loads 14 realistic test incidents across Central Stockholm, Södermalm, Vasastan, and nearby transit stops.")
            ) {
                Button {
                    loadTestIncidents()
                } label: {
                    HStack {
                        Image(systemName: testIncidentsLoaded ? "checkmark.circle.fill" : "arrow.triangle.2.circlepath")
                            .foregroundStyle(testIncidentsLoaded ? HavnTheme.safe : HavnTheme.brand)
                        Text(testIncidentsLoaded ? "14 Test Incidents Reloaded" : "Reload Stockholm Test Incidents")
                            .foregroundStyle(testIncidentsLoaded ? HavnTheme.safe : .primary)
                    }
                }
            }
            #endif

            Section(header: Text("Help & Guide")) {
                Button {
                    isReplayingOnboarding = true
                } label: {
                    Label("Replay Welcome Tutorial", systemImage: "book.pages")
                }
            }

            Section(header: Text("About Havn")) {
                LabeledContent("Stored Incidents", value: "\(incidents.count)")
                LabeledContent("Version", value: appVersion)
            }
        }
        .navigationTitle("App Settings")
        .navigationBarTitleDisplayMode(.inline)
        .fullScreenCover(isPresented: $isReplayingOnboarding) {
            OnboardingView(
                isReplay: true,
                onComplete: {
                    isReplayingOnboarding = false
                },
                onOpenMyPage: {
                    isReplayingOnboarding = false
                    dismiss()
                }
            )
        }
        .alert("Purge Expired Incidents?", isPresented: $showingClearExpiredConfirmation) {
            Button("Cancel", role: .cancel) {}
            Button("Delete", role: .destructive) {
                purgeExpiredIncidents()
            }
        } message: {
            Text("This will remove all reports older than 48 hours from your local storage.")
        }
        .confirmationDialog(
            "Remove all your places and contacts?",
            isPresented: $showingRemoveAllPlacesConfirmation,
            titleVisibility: .visible
        ) {
            Button("Remove All", role: .destructive) {
                store.removeAll()
            }
        } message: {
            Text("Home, temporary home, saved places, and trusted contacts will be deleted from this phone.")
        }
    }

    private func purgeExpiredIncidents() {
        let cutoff = Calendar.current.date(byAdding: .hour, value: -48, to: Date()) ?? Date()
        for incident in incidents where incident.timestamp < cutoff {
            if let audioFile = incident.audioFileName {
                VoiceMemoService.shared.deleteVoiceMemo(fileName: audioFile)
            }
            modelContext.delete(incident)
        }
        try? modelContext.save()
    }

    #if DEBUG
    private func loadTestIncidents() {
        var existingByExtId: [String: Incident] = [:]
        var existingByTitle: [String: Incident] = [:]
        for item in incidents {
            if let extId = item.externalId {
                existingByExtId[extId] = item
            }
            existingByTitle[item.title] = item
        }

        let samples = SampleIncidents.createSampleIncidents()
        for sample in samples {
            if let extId = sample.externalId, let matched = existingByExtId[extId] {
                matched.timestamp = sample.timestamp
                matched.latitude = sample.latitude
                matched.longitude = sample.longitude
                matched.details = sample.details
            } else if let matched = existingByTitle[sample.title] {
                matched.externalId = sample.externalId
                matched.timestamp = sample.timestamp
                matched.latitude = sample.latitude
                matched.longitude = sample.longitude
                matched.details = sample.details
            } else {
                modelContext.insert(sample)
            }
        }
        try? modelContext.save()
        withAnimation {
            testIncidentsLoaded = true
        }
    }
    #endif
}
