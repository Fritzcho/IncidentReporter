import SwiftUI
import SwiftData

/// Personal safety hub: profile & membership, setup readiness, saved places, trusted contacts,
/// and quick links to route/alert preferences, Guardian tracking, and app settings.
struct MyPageView: View {
    private enum ActiveSheet: Identifiable {
        case auth
        case membership
        case home
        case temporaryHome
        case place(SavedPlace?)
        case contact(TrustedContact?)
        case guardianTrack(String)

        var id: String {
            switch self {
            case .auth: return "auth"
            case .membership: return "membership"
            case .home: return "home"
            case .temporaryHome: return "temporaryHome"
            case .place(let place): return "place-\(place?.id.uuidString ?? "new")"
            case .contact(let contact): return "contact-\(contact?.id.uuidString ?? "new")"
            case .guardianTrack(let code): return "guardianTrack-\(code)"
            }
        }
    }

    @State private var authService = AuthService.shared
    @State private var subscriptionService = SubscriptionService.shared
    @State private var store = MyPlacesStore.shared
    @State private var activeSheet: ActiveSheet?

    @AppStorage("routeCaution") private var routeCaution: RouteCaution = .balanced
    @AppStorage("preferredTravelMode") private var preferredTravelMode: PreferredTravelMode = .automatic
    @AppStorage("proximityAlertsEnabled") private var proximityAlertsEnabled = true
    @AppStorage("proximityAlertDistance") private var proximityAlertDistance = 500.0
    @AppStorage("routeAlertsEnabled") private var routeAlertsEnabled = true

    private var completedSetupCount: Int {
        (store.home != nil ? 1 : 0) + (!store.contacts.isEmpty ? 1 : 0)
    }

    private var needsSafetySetup: Bool {
        completedSetupCount < 2
    }

    private var routePreferencesSummary: String {
        let distanceLabel: String
        if !proximityAlertsEnabled {
            distanceLabel = String(localized: "Alerts off")
        } else if proximityAlertDistance >= 1000 {
            distanceLabel = "1 km"
        } else {
            distanceLabel = "\(Int(proximityAlertDistance)) m"
        }
        return "\(cautionSummary) • \(distanceLabel)"
    }

    private var cautionSummary: String {
        switch routeCaution {
        case .fastest: return String(localized: "Fastest")
        case .balanced: return String(localized: "Balanced")
        case .careful: return String(localized: "Careful")
        }
    }

    var body: some View {
        NavigationStack {
            Form {
                accountSection

                if needsSafetySetup {
                    safetySetupSection
                }

                placesSection
                contactsSection
                preferencesSection
            }
            .navigationTitle("My Page")
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    NavigationLink {
                        SettingsView()
                    } label: {
                        Image(systemName: "gearshape")
                    }
                    .accessibilityLabel("App Settings")
                }
            }
            .sheet(item: $activeSheet) { sheet in
                sheetContent(sheet)
            }
        }
    }

    // MARK: - Sections

    private var accountSection: some View {
        Section {
            AccountMembershipCard(
                isSignedIn: authService.isSignedIn,
                displayName: authService.displayName,
                email: authService.session?.email ?? authService.profile?.email,
                tier: subscriptionService.effectiveTier,
                organizationName: authService.activeOrganizationName,
                isVerifiedReporter: authService.isVerifiedReporter
            ) {
                activeSheet = authService.isSignedIn ? .membership : .auth
            }

            Button {
                activeSheet = .membership
            } label: {
                HStack(spacing: 10) {
                    Image(systemName: subscriptionService.effectiveTier.isPremium ? "sparkles" : "crown.fill")
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(
                            subscriptionService.effectiveTier == .b2bOrg ? HavnTheme.partner : HavnTheme.brand
                        )
                        .frame(width: 24)

                    Text(subscriptionService.effectiveTier.isPremium ? "Manage Membership" : "Havn Plus & Campus Access")
                        .font(.subheadline.weight(.medium))
                        .foregroundStyle(.primary)

                    Spacer()

                    Image(systemName: "chevron.right")
                        .font(.caption.weight(.semibold))
                        .foregroundStyle(.tertiary)
                }
                .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
        }
    }

    private var safetySetupSection: some View {
        Section {
            HStack {
                Text("Safety Setup")
                    .font(.subheadline.weight(.semibold))
                Spacer()
                Text("\(completedSetupCount) of 2 ready")
                    .font(.caption.weight(.semibold))
                    .foregroundStyle(HavnTheme.brand)
                    .padding(.horizontal, 8)
                    .padding(.vertical, 3)
                    .background(HavnTheme.brand.opacity(0.14), in: Capsule())
            }

            setupChecklistRow(
                title: "Set Your Home Address",
                subtitle: "Enables 1-tap safe routing home from the map",
                isDone: store.home != nil
            ) {
                activeSheet = .home
            }

            setupChecklistRow(
                title: "Add a Trusted Contact",
                subtitle: "Alerted automatically if your Safety Timer expires",
                isDone: !store.contacts.isEmpty
            ) {
                activeSheet = .contact(nil)
            }
        } footer: {
            Text("Everything you add here stays privately on this iPhone.")
        }
    }

    @ViewBuilder
    private func setupChecklistRow(
        title: LocalizedStringKey,
        subtitle: LocalizedStringKey,
        isDone: Bool,
        action: @escaping () -> Void
    ) -> some View {
        Button(action: action) {
            HStack(spacing: 12) {
                Image(systemName: isDone ? "checkmark.circle.fill" : "circle")
                    .font(.title3)
                    .foregroundStyle(isDone ? HavnTheme.safe : HavnTheme.brand)

                VStack(alignment: .leading, spacing: 2) {
                    Text(title)
                        .font(.subheadline.weight(.medium))
                        .foregroundStyle(isDone ? .secondary : .primary)
                        .strikethrough(isDone)
                    Text(subtitle)
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }

                Spacer(minLength: 4)

                if !isDone {
                    Image(systemName: "chevron.right")
                        .font(.caption.weight(.semibold))
                        .foregroundStyle(.tertiary)
                }
            }
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .disabled(isDone)
    }

    private var placesSection: some View {
        Section {
            if let home = store.home {
                Button { activeSheet = .home } label: {
                    SavedPlaceRow(
                        systemImage: "house.fill",
                        tint: HavnTheme.brand,
                        title: home.label,
                        address: home.address,
                        showChevron: true
                    )
                }
                .buttonStyle(.plain)
                .swipeActions {
                    Button("Remove", role: .destructive) { store.home = nil }
                }
            } else {
                Button { activeSheet = .home } label: {
                    Label("Set Home", systemImage: "house")
                }
            }

            if let temporary = store.activeTemporaryHome {
                Button { activeSheet = .temporaryHome } label: {
                    SavedPlaceRow(
                        systemImage: "moon.zzz.fill",
                        tint: HavnTheme.partner,
                        title: temporary.place.label,
                        address: temporary.place.address,
                        detail: Text("Until \(temporary.until, format: .dateTime.weekday().hour().minute())"),
                        badge: "Active",
                        showChevron: true
                    )
                }
                .buttonStyle(.plain)
                .swipeActions {
                    Button("End Now", role: .destructive) { store.temporaryHome = nil }
                }
            } else {
                Button { activeSheet = .temporaryHome } label: {
                    Label("Add Temporary Home", systemImage: "moon.zzz")
                }
            }

            ForEach(store.places) { place in
                Button { activeSheet = .place(place) } label: {
                    SavedPlaceRow(
                        systemImage: "mappin",
                        tint: HavnTheme.warning,
                        title: place.label,
                        address: place.address,
                        showChevron: true
                    )
                }
                .buttonStyle(.plain)
            }
            .onDelete { store.places.remove(atOffsets: $0) }

            Button { activeSheet = .place(nil) } label: {
                Label("Add Saved Place", systemImage: "plus.circle")
            }
        } header: {
            Text("My Places")
        } footer: {
            Text("Staying somewhere else tonight? Add a temporary home and \"Home\" on the map routes there until it ends.")
        }
    }

    private var contactsSection: some View {
        Section {
            ForEach(store.contacts) { contact in
                let isPrimary = contact.id == store.contacts.first?.id
                Button { activeSheet = .contact(contact) } label: {
                    TrustedContactRow(
                        name: contact.name,
                        phone: contact.phone,
                        isPrimary: isPrimary,
                        showChevron: true
                    )
                }
                .buttonStyle(.plain)
                .swipeActions(edge: .leading, allowsFullSwipe: true) {
                    if !isPrimary {
                        Button {
                            withAnimation {
                                store.setPrimaryContact(contact)
                            }
                        } label: {
                            Label("Primary", systemImage: "star.fill")
                        }
                        .tint(HavnTheme.brand)
                    }
                }
                .contextMenu {
                    if !isPrimary {
                        Button {
                            withAnimation {
                                store.setPrimaryContact(contact)
                            }
                        } label: {
                            Label("Make Primary for Safety Timer", systemImage: "star.fill")
                        }
                    }
                    Button(role: .destructive) {
                        withAnimation {
                            store.deleteContact(contact)
                        }
                    } label: {
                        Label("Remove Contact", systemImage: "trash")
                    }
                }
            }
            .onDelete { store.contacts.remove(atOffsets: $0) }
            .onMove { store.contacts.move(fromOffsets: $0, toOffset: $1) }

            Button { activeSheet = .contact(nil) } label: {
                Label("Add Trusted Contact", systemImage: "person.badge.plus")
            }
        } header: {
            Text("Trusted Contacts")
        } footer: {
            if store.contacts.count > 1 {
                Text("Your Primary contact is alerted first if your Safety Timer expires. Swipe right on any contact or tap to change who is Primary.")
            } else {
                Text("Your Primary contact is alerted if your Safety Timer expires without a check-in.")
            }
        }
    }

    private var preferencesSection: some View {
        Section("Safety & Settings") {
            NavigationLink {
                SafetyPreferencesView()
            } label: {
                HStack(spacing: 12) {
                    Image(systemName: "point.bottomleft.forward.to.point.topright.scurvepath")
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(HavnTheme.brand)
                        .frame(width: 24)

                    VStack(alignment: .leading, spacing: 2) {
                        Text("Safe Routes & Alerts")
                            .font(.subheadline.weight(.medium))
                            .foregroundStyle(.primary)
                        Text(routePreferencesSummary)
                            .font(.caption)
                            .foregroundStyle(.secondary)
                    }
                }
            }

            Button {
                activeSheet = .guardianTrack("")
            } label: {
                HStack(spacing: 12) {
                    Image(systemName: "dot.radiowaves.left.and.right")
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(HavnTheme.brand)
                        .frame(width: 24)

                    VStack(alignment: .leading, spacing: 2) {
                        Text("Follow a Friend's Live Walk")
                            .font(.subheadline.weight(.medium))
                            .foregroundStyle(.primary)
                        Text("Enter a Guardian code to track someone home")
                            .font(.caption)
                            .foregroundStyle(.secondary)
                    }

                    Spacer()

                    Image(systemName: "chevron.right")
                        .font(.caption.weight(.semibold))
                        .foregroundStyle(.tertiary)
                }
                .contentShape(Rectangle())
            }
            .buttonStyle(.plain)

            NavigationLink {
                SettingsView()
            } label: {
                HStack(spacing: 12) {
                    Image(systemName: "gearshape")
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(.secondary)
                        .frame(width: 24)

                    VStack(alignment: .leading, spacing: 2) {
                        Text("App Settings & Privacy")
                            .font(.subheadline.weight(.medium))
                            .foregroundStyle(.primary)
                        Text("Language, shake trigger, ignored dangers & data")
                            .font(.caption)
                            .foregroundStyle(.secondary)
                    }
                }
            }
        }
    }

    // MARK: - Sheets

    @ViewBuilder
    private func sheetContent(_ sheet: ActiveSheet) -> some View {
        switch sheet {
        case .auth:
            AuthSheet()
        case .membership:
            MembershipSheet()
        case .home:
            PlacePickerSheet(purpose: .home, existing: store.home) { place, _ in
                store.home = place
            }
        case .temporaryHome:
            PlacePickerSheet(
                purpose: .temporaryHome,
                existing: store.activeTemporaryHome?.place,
                until: store.activeTemporaryHome?.until
            ) { place, until in
                store.temporaryHome = TemporaryHome(
                    place: place,
                    until: until ?? .now.addingTimeInterval(12 * 3600)
                )
            }
        case .place(let existing):
            PlacePickerSheet(purpose: .place, existing: existing) { place, _ in
                if let index = store.places.firstIndex(where: { $0.id == place.id }) {
                    store.places[index] = place
                } else {
                    store.places.append(place)
                }
            }
        case .contact(let existing):
            let isExistingPrimary = existing != nil && existing?.id == store.contacts.first?.id
            TrustedContactSheet(
                contact: existing,
                isPrimary: existing == nil ? store.contacts.isEmpty : isExistingPrimary,
                canTogglePrimary: !store.contacts.isEmpty && !(existing != nil && store.contacts.count == 1),
                onSave: { contact, makePrimary in
                    if let index = store.contacts.firstIndex(where: { $0.id == contact.id }) {
                        store.contacts[index] = contact
                    } else {
                        store.contacts.append(contact)
                    }
                    if makePrimary {
                        store.setPrimaryContact(contact)
                    }
                },
                onDelete: existing.map { contact in
                    { store.deleteContact(contact) }
                }
            )
        case .guardianTrack(let code):
            GuardianTrackSheet(initialShareCode: code)
        }
    }
}

/// Focused sub-page for Safe Route calculation behavior and Proximity/Route Alert notifications.
private struct SafetyPreferencesView: View {
    @AppStorage("routeCaution") private var routeCaution: RouteCaution = .balanced
    @AppStorage("preferredTravelMode") private var preferredTravelMode: PreferredTravelMode = .automatic
    @AppStorage("proximityAlertsEnabled") private var proximityAlertsEnabled = true
    @AppStorage("proximityAlertDistance") private var proximityAlertDistance = 500.0
    @AppStorage("routeAlertsEnabled") private var routeAlertsEnabled = true

    var body: some View {
        Form {
            Section {
                Picker("How Careful", selection: $routeCaution) {
                    ForEach(RouteCaution.allCases) { caution in
                        Text(caution.title).tag(caution)
                    }
                }
                .pickerStyle(.segmented)

                Picker("Start With", selection: $preferredTravelMode) {
                    ForEach(PreferredTravelMode.allCases) { mode in
                        Text(mode.title).tag(mode)
                    }
                }
            } header: {
                Text("Safe Routes")
            } footer: {
                Text(routeCaution.explanation)
            }

            Section {
                Toggle("Warn Me Near Dangers", isOn: $proximityAlertsEnabled)
                    .tint(HavnTheme.brand)

                if proximityAlertsEnabled {
                    Picker("Warning Distance", selection: $proximityAlertDistance) {
                        Text("200 m").tag(200.0)
                        Text("500 m").tag(500.0)
                        Text("1 km").tag(1000.0)
                    }
                }

                Toggle("Changes on My Route", isOn: $routeAlertsEnabled)
                    .tint(HavnTheme.brand)
            } header: {
                Text("Danger Alerts")
            } footer: {
                Text("Route alerts notify you when a new danger appears along your path and Havn finds a safer detour.")
            }
        }
        .navigationTitle("Safe Routes & Alerts")
        .navigationBarTitleDisplayMode(.inline)
    }
}

/// Add or edit a trusted contact, with Primary Safety Timer toggle and Remove Contact option.
private struct TrustedContactSheet: View {
    let contact: TrustedContact?
    let canTogglePrimary: Bool
    let onSave: (TrustedContact, Bool) -> Void
    let onDelete: (() -> Void)?

    @State private var name: String
    @State private var phone: String
    @State private var makePrimary: Bool
    @Environment(\.dismiss) private var dismiss

    init(
        contact: TrustedContact?,
        isPrimary: Bool,
        canTogglePrimary: Bool,
        onSave: @escaping (TrustedContact, Bool) -> Void,
        onDelete: (() -> Void)? = nil
    ) {
        self.contact = contact
        self.canTogglePrimary = canTogglePrimary
        self.onSave = onSave
        self.onDelete = onDelete
        _name = State(initialValue: contact?.name ?? "")
        _phone = State(initialValue: contact?.phone ?? "")
        _makePrimary = State(initialValue: isPrimary)
    }

    var body: some View {
        NavigationStack {
            Form {
                Section("Contact Info") {
                    EmergencyContactInputView(contactName: $name, contactPhone: $phone)
                }

                if canTogglePrimary {
                    Section {
                        Toggle("Primary Safety Timer Contact", isOn: $makePrimary)
                            .tint(HavnTheme.brand)
                    } footer: {
                        Text("Alerted automatically if your Safety Timer runs out without a check-in.")
                    }
                }

                if let onDelete {
                    Section {
                        Button(role: .destructive) {
                            onDelete()
                            dismiss()
                        } label: {
                            Label("Remove Contact", systemImage: "trash")
                        }
                    }
                }
            }
            .navigationTitle(contact == nil ? "New Contact" : "Edit Contact")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") { dismiss() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Save") {
                        var saved = contact ?? TrustedContact(name: "", phone: "")
                        saved.name = name.trimmingCharacters(in: .whitespaces)
                        saved.phone = phone.trimmingCharacters(in: .whitespaces)
                        onSave(saved, makePrimary)
                        dismiss()
                    }
                    .disabled(phone.trimmingCharacters(in: .whitespaces).isEmpty)
                }
            }
        }
        .presentationDetents([.medium])
        .presentationDragIndicator(.visible)
    }
}

#Preview {
    MyPageView()
        .modelContainer(for: Incident.self, inMemory: true)
}
