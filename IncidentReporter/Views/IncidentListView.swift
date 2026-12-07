import SwiftUI
import SwiftData
import CoreLocation

enum IncidentSourceTab: String, CaseIterable, Identifiable {
    case community = "Community"
    case police = "Police"

    var id: String { rawValue }
}

struct IncidentListView: View {
    @Query(sort: \Incident.timestamp, order: .reverse) private var incidents: [Incident]
    @Environment(\.modelContext) private var modelContext

    @AppStorage("incidentTimeFilter") private var timeFilter: IncidentTimeFilter = .twelveHours

    @State private var locationManager = LocationManager()
    @State private var ignoredStore = IgnoredIncidentStore.shared
    @State private var searchText = ""
    @State private var selectedIncident: Incident?
    @State private var selectedTab: IncidentSourceTab = .community

    private var tabFilteredIncidents: [Incident] {
        incidents.filter { incident in
            let matchesSource = selectedTab == .police ? incident.isPoliceReport : !incident.isPoliceReport
            guard matchesSource else { return false }
            if let cutoff = timeFilter.cutoffDate {
                return incident.timestamp >= cutoff
            }
            return true
        }
    }

    private var filteredIncidents: [Incident] {
        guard !searchText.isEmpty else { return tabFilteredIncidents }
        return tabFilteredIncidents.filter {
            $0.title.localizedCaseInsensitiveContains(searchText) ||
            $0.category.rawValue.localizedCaseInsensitiveContains(searchText) ||
            $0.details.localizedCaseInsensitiveContains(searchText)
        }
    }

    var body: some View {
        NavigationStack {
            VStack(spacing: 0) {
                Picker("Incident Source", selection: $selectedTab) {
                    ForEach(IncidentSourceTab.allCases) { tab in
                        Text(LocalizedStringKey(tab.rawValue)).tag(tab)
                    }
                }
                .pickerStyle(.segmented)
                .padding(.horizontal, HavnTheme.screenPadding)
                .padding(.top, 8)
                .padding(.bottom, 6)

                List {
                    if filteredIncidents.isEmpty {
                        ContentUnavailableView(
                            selectedTab == .community ? "No Community Reports" : "No Police Alerts",
                            systemImage: selectedTab == .community ? "person.3.fill" : "shield.badge.checkmark",
                            description: Text(emptyStateDescription)
                        )
                    } else {
                        ForEach(filteredIncidents) { incident in
                            Button {
                                selectedIncident = incident
                            } label: {
                                IncidentRowView(
                                    incident: incident,
                                    distanceText: formattedDistance(to: incident),
                                    isIgnored: ignoredStore.isIgnored(incident)
                                )
                            }
                            .buttonStyle(.plain)
                        }
                    }
                }
            }
            .searchable(text: $searchText, prompt: "Search alerts, categories, advice...")
            .refreshable {
                await refreshAlerts()
            }
            .navigationTitle("Safety Alerts")
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Menu {
                        Picker("Time Window", selection: $timeFilter) {
                            ForEach(IncidentTimeFilter.allCases) { filter in
                                Text(filter.displayName).tag(filter)
                            }
                        }
                    } label: {
                        Label(timeFilter.rawValue, systemImage: "line.3.horizontal.decrease.circle")
                            .labelStyle(.titleAndIcon)
                            .font(.subheadline.weight(.medium))
                    }
                    .accessibilityLabel("Filter by time window")
                }
            }
            .task {
                locationManager.requestLocationAuthorization()
            }
            .sheet(item: $selectedIncident) { incident in
                IncidentDetailSheet(
                    incident: incident,
                    userLocation: locationManager.userLocation
                )
            }
        }
    }

    private var emptyStateDescription: LocalizedStringKey {
        if !searchText.isEmpty {
            return "No alerts match your search."
        }
        return selectedTab == .community
            ? "No community incidents reported in the selected time window."
            : "No active police incidents in this area for the selected time window."
    }

    private func formattedDistance(to incident: Incident) -> String? {
        guard let userLocation = locationManager.userLocation else { return nil }
        let target = CLLocation(latitude: incident.latitude, longitude: incident.longitude)
        let meters = userLocation.distance(from: target)
        if meters < 1000 {
            return "\(Int(meters)) m"
        }
        return String(format: "%.1f km", meters / 1000)
    }

    private func refreshAlerts() async {
        let reference = locationManager.userLocation ?? CLLocation(latitude: 59.3326, longitude: 18.0649)
        await PoliceAPIService.syncWithDatabase(
            modelContext: modelContext,
            referenceLocation: reference,
            force: true
        )
        await syncCrowdsourcedIncidents()
    }

    private func syncCrowdsourcedIncidents() async {
        guard SupabaseConfig.isConfigured else { return }
        do {
            let remoteReports = try await SupabaseService.shared.fetchIncidents(hoursAgo: 48)
            var existingById: [UUID: Incident] = [:]
            for item in incidents {
                existingById[item.id] = item
            }

            for report in remoteReports {
                let cachedAudioFileName = await VoiceMemoService.shared.cacheRemoteVoiceMemoIfNeeded(from: report.audioFileURL)
                if let matched = existingById[report.id] {
                    matched.stillThereCount = report.stillThereCount
                    matched.safeNowCount = report.safeNowCount
                    if matched.audioFileName == nil, let cachedAudioFileName {
                        matched.audioFileName = cachedAudioFileName
                    }
                    if matched.audioDurationSeconds == nil, let duration = report.audioDurationSeconds {
                        matched.audioDurationSeconds = duration
                    }
                } else {
                    let cat = IncidentCategory(rawValue: report.category) ?? .harassment
                    let sev = IncidentSeverity(rawValue: report.severity) ?? .medium
                    let newAlert = Incident(
                        id: report.id,
                        externalId: report.externalId,
                        isPoliceReport: report.isPoliceReport,
                        title: report.title,
                        details: report.details,
                        latitude: report.latitude,
                        longitude: report.longitude,
                        category: cat,
                        severity: sev,
                        timestamp: report.createdAt,
                        reportedBy: report.reportedBy,
                        audioFileName: cachedAudioFileName,
                        audioDurationSeconds: report.audioDurationSeconds,
                        stillThereCount: report.stillThereCount,
                        safeNowCount: report.safeNowCount
                    )
                    modelContext.insert(newAlert)
                }
            }
            try? modelContext.save()
        } catch {
            print("[IncidentListView] Crowdsourced sync failed: \(error.localizedDescription)")
        }
    }
}
