import SwiftUI

/// Consolidated map layers, recency filter, map style, and manual refresh sheet.
struct MapLayersSheet: View {
    @Binding var isSatelliteStyle: Bool
    @Binding var showPoliceReports: Bool
    @Binding var showSafeHavens: Bool
    @Binding var showTransitStops: Bool
    @Binding var timeFilter: IncidentTimeFilter
    let isSyncing: Bool
    let onSyncNow: () -> Void

    @Environment(\.dismiss) private var dismiss

    var body: some View {
        NavigationStack {
            Form {
                Section("Map Style") {
                    Picker("Map Style", selection: $isSatelliteStyle) {
                        Label("Standard", systemImage: "map").tag(false)
                        Label("Satellite", systemImage: "globe.europe.africa.fill").tag(true)
                    }
                    .pickerStyle(.segmented)
                    .listRowBackground(Color.clear)
                    .listRowInsets(EdgeInsets(top: 6, leading: 0, bottom: 6, trailing: 0))
                }

                Section("Visible Layers") {
                    Toggle(isOn: $showPoliceReports) {
                        Label {
                            VStack(alignment: .leading, spacing: 2) {
                                Text("Swedish Police Reports")
                                Text("Official Polisen.se incidents nearby")
                                    .font(.caption)
                                    .foregroundStyle(.secondary)
                            }
                        } icon: {
                            Image(systemName: "shield.fill")
                                .foregroundStyle(.blue)
                        }
                    }

                    Toggle(isOn: $showSafeHavens) {
                        Label {
                            VStack(alignment: .leading, spacing: 2) {
                                Text("Safe Havens")
                                Text("Staffed 24/7 spots & shelters")
                                    .font(.caption)
                                    .foregroundStyle(.secondary)
                            }
                        } icon: {
                            Image(systemName: "cross.case.fill")
                                .foregroundStyle(HavnTheme.safe)
                        }
                    }

                    Toggle(isOn: $showTransitStops) {
                        Label {
                            VStack(alignment: .leading, spacing: 2) {
                                Text("Public Transit Stops")
                                Text("Subway & commuter train departures")
                                    .font(.caption)
                                    .foregroundStyle(.secondary)
                            }
                        } icon: {
                            Image(systemName: "tram.fill")
                                .foregroundStyle(HavnTheme.brand)
                        }
                    }
                }

                Section {
                    Picker("Show Incidents From", selection: $timeFilter) {
                        ForEach(IncidentTimeFilter.allCases) { filter in
                            Text(filter.displayName).tag(filter)
                        }
                    }
                } header: {
                    Text("Incident Recency")
                } footer: {
                    Text("Safe routes always avoid active dangers from the last 24 hours regardless of map filters.")
                }

                Section {
                    Button {
                        onSyncNow()
                    } label: {
                        HStack {
                            Label("Refresh Alerts Now", systemImage: "arrow.triangle.2.circlepath")
                            Spacer()
                            if isSyncing {
                                ProgressView()
                                    .controlSize(.small)
                            }
                        }
                    }
                    .disabled(isSyncing)
                }
            }
            .navigationTitle("Map Layers & Filters")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button("Done") { dismiss() }
                }
            }
        }
        .presentationDetents([.medium, .large])
        .presentationDragIndicator(.visible)
    }
}

#Preview {
    MapLayersSheet(
        isSatelliteStyle: .constant(false),
        showPoliceReports: .constant(true),
        showSafeHavens: .constant(true),
        showTransitStops: .constant(true),
        timeFilter: .constant(.twelveHours),
        isSyncing: false,
        onSyncNow: {}
    )
}
