import SwiftUI
import CoreLocation
import UserNotifications

/// Full-screen multi-step welcome walkthrough and quick-setup flow for new Havn users.
/// Can also be replayed at any time from Settings (`isReplay: true`).
struct OnboardingView: View {
    var isReplay: Bool = false
    let onComplete: () -> Void
    var onOpenMyPage: (() -> Void)? = nil

    @AppStorage("appLanguage") private var appLanguage: String = "en"
    @State private var currentPage = 0
    @State private var locationManager = LocationManager()
    @State private var notificationStatus: UNAuthorizationStatus = .notDetermined
    @State private var isRequestingNotifications = false
    @State private var placesStore = MyPlacesStore.shared

    private let totalPages = 5

    private var activeAccent: Color {
        switch currentPage {
        case 1: return HavnTheme.safe
        case 2: return HavnTheme.brand
        case 3: return HavnTheme.partner
        default: return HavnTheme.brand
        }
    }

    private var isLocationGranted: Bool {
        #if os(visionOS)
        locationManager.authorizationStatus == .authorizedWhenInUse
        #else
        locationManager.authorizationStatus == .authorizedWhenInUse
            || locationManager.authorizationStatus == .authorizedAlways
        #endif
    }

    private var isLocationDenied: Bool {
        locationManager.authorizationStatus == .denied || locationManager.authorizationStatus == .restricted
    }

    private var isNotificationsGranted: Bool {
        notificationStatus == .authorized
            || notificationStatus == .provisional
            || notificationStatus == .ephemeral
    }

    private var isNotificationsDenied: Bool {
        notificationStatus == .denied
    }

    private var safetySetupComplete: Bool {
        placesStore.home != nil && !placesStore.contacts.isEmpty
    }

    var body: some View {
        VStack(spacing: 0) {
            topBar

            TabView(selection: $currentPage) {
                welcomePage.tag(0)
                safetyMapPage.tag(1)
                safeRoutesPage.tag(2)
                safetyToolkitPage.tag(3)
                quickSetupPage.tag(4)
            }
            .tabViewStyle(.page(indexDisplayMode: .never))
            .animation(.easeInOut(duration: 0.25), value: currentPage)

            bottomControls
        }
        .background(backgroundGradient.ignoresSafeArea())
        .environment(\.locale, Locale(identifier: appLanguage))
        .task {
            await refreshNotificationStatus()
        }
        .onChange(of: currentPage) { _, newPage in
            if newPage == totalPages - 1 {
                Task { await refreshNotificationStatus() }
            }
        }
    }

    // MARK: - Background & Chrome

    private var backgroundGradient: some View {
        ZStack(alignment: .top) {
            Color(.systemGroupedBackground)
            RadialGradient(
                colors: [activeAccent.opacity(0.18), .clear],
                center: .top,
                startRadius: 20,
                endRadius: 360
            )
            .animation(.easeInOut(duration: 0.35), value: currentPage)
        }
    }

    private var topBar: some View {
        HStack {
            HStack(spacing: 6) {
                Image(systemName: "shield.checkered")
                    .font(.subheadline.weight(.bold))
                    .foregroundStyle(activeAccent)
                Text("Havn")
                    .font(.subheadline.weight(.bold))
                    .foregroundStyle(.primary)
            }
            .padding(.horizontal, 12)
            .padding(.vertical, 6)
            .background(.ultraThinMaterial, in: Capsule())

            Spacer()

            if currentPage < totalPages - 1 || isReplay {
                Button(isReplay ? "Close" : "Skip") {
                    onComplete()
                }
                .font(.subheadline.weight(.semibold))
                .foregroundStyle(.secondary)
                .padding(.horizontal, 8)
                .padding(.vertical, 6)
            }
        }
        .padding(.horizontal, 20)
        .padding(.top, 12)
        .padding(.bottom, 4)
    }

    private var bottomControls: some View {
        VStack(spacing: 14) {
            OnboardingPageIndicator(
                pageCount: totalPages,
                currentIndex: currentPage,
                activeColor: activeAccent
            )

            if currentPage < totalPages - 1 {
                HStack(spacing: 12) {
                    if currentPage > 0 {
                        Button {
                            withAnimation(.snappy) {
                                currentPage -= 1
                            }
                        } label: {
                            Image(systemName: "chevron.left")
                                .font(.headline.weight(.semibold))
                                .frame(width: 50, height: 50)
                                .background(
                                    RoundedRectangle(cornerRadius: HavnTheme.controlRadius, style: .continuous)
                                        .fill(Color(.secondarySystemGroupedBackground))
                                )
                        }
                        .buttonStyle(.plain)
                        .accessibilityLabel("Previous step")
                    }

                    Button {
                        withAnimation(.snappy) {
                            currentPage += 1
                        }
                    } label: {
                        HStack(spacing: 8) {
                            Text("Continue")
                            Image(systemName: "arrow.right")
                                .font(.subheadline.weight(.bold))
                        }
                    }
                    .buttonStyle(.havnPrimary(color: activeAccent))
                }
            } else {
                VStack(spacing: 10) {
                    Button {
                        onComplete()
                    } label: {
                        Text(isReplay ? "Done" : "Start Exploring")
                    }
                    .buttonStyle(.havnPrimary(color: HavnTheme.brand))

                    if let onOpenMyPage, !safetySetupComplete {
                        Button {
                            onComplete()
                            onOpenMyPage()
                        } label: {
                            Label("Set Up Home & Contacts", systemImage: "house.and.flag.fill")
                        }
                        .buttonStyle(.havnSecondary(color: HavnTheme.brand))
                    }
                }
            }
        }
        .padding(.horizontal, 20)
        .padding(.top, 12)
        .padding(.bottom, 20)
    }

    // MARK: - Pages

    private var welcomePage: some View {
        onboardingScrollContainer {
            heroEmblem(
                primaryIcon: "shield.lefthalf.filled",
                secondaryIcons: [("map.fill", HavnTheme.safe), ("figure.walk", HavnTheme.partner)],
                tint: HavnTheme.brand
            )

            VStack(spacing: 10) {
                Text("Welcome to Havn")
                    .font(.largeTitle.bold())
                    .multilineTextAlignment(.center)

                Text("Feel safer on every walk. Live awareness combining Swedish Police data, community reports, and personal safety tools.")
                    .font(.body)
                    .foregroundStyle(.secondary)
                    .multilineTextAlignment(.center)
            }

            languagePickerCard

            VStack(spacing: 10) {
                OnboardingFeatureRow(
                    systemImage: "waveform.path.ecg",
                    tint: HavnTheme.brand,
                    title: "Real-Time Awareness",
                    subtitle: "Live police events, crowdsourced alerts, and transit safety updates in one place."
                )
                OnboardingFeatureRow(
                    systemImage: "lock.shield.fill",
                    tint: HavnTheme.safe,
                    title: "Privacy-First by Design",
                    subtitle: "Your Home, saved places, and trusted contacts stay strictly on this phone."
                )
                OnboardingFeatureRow(
                    systemImage: "heart.circle.fill",
                    tint: HavnTheme.partner,
                    title: "Core Safety Always Free",
                    subtitle: "Viewing alerts, safe routes, and reporting dangers never require a subscription."
                )
            }
        }
    }

    private var safetyMapPage: some View {
        onboardingScrollContainer {
            heroEmblem(
                primaryIcon: "map.fill",
                secondaryIcons: [("shield.fill", HavnTheme.brand), ("cross.case.fill", HavnTheme.safe)],
                tint: HavnTheme.safe
            )

            VStack(spacing: 10) {
                Text("See What's Happening Nearby")
                    .font(.title.bold())
                    .multilineTextAlignment(.center)

                Text("Explore live safety signals around you and toggle map layers whenever you need them.")
                    .font(.body)
                    .foregroundStyle(.secondary)
                    .multilineTextAlignment(.center)
            }

            VStack(spacing: 10) {
                OnboardingFeatureRow(
                    systemImage: "exclamationmark.triangle.fill",
                    tint: HavnTheme.warning,
                    title: "Police & Community Alerts",
                    subtitle: "Verified Swedish Police reports alongside community pins. Confirm if still active or mark safe now."
                )
                OnboardingFeatureRow(
                    systemImage: "building.2.fill",
                    tint: HavnTheme.safe,
                    title: "Safe Havens (Trygga platser)",
                    subtitle: "Spot nearby 24/7 open stores, pharmacies, police stations, and staffed transit hubs."
                )
                OnboardingFeatureRow(
                    systemImage: "bell.and.waves.left.and.right.fill",
                    tint: HavnTheme.danger,
                    title: "Automatic Proximity Warnings",
                    subtitle: "Get notified before walking into a recently reported incident zone."
                )
            }
        }
    }

    private var safeRoutesPage: some View {
        onboardingScrollContainer {
            heroEmblem(
                primaryIcon: "point.topleft.down.to.point.bottomright.curvepath.fill",
                secondaryIcons: [("tram.fill", HavnTheme.brand), ("house.fill", HavnTheme.safe)],
                tint: HavnTheme.brand
            )

            VStack(spacing: 10) {
                Text("Take the Safer Path Home")
                    .font(.title.bold())
                    .multilineTextAlignment(.center)

                Text("Plan walking and SL public transport routes designed to steer clear of active hazards.")
                    .font(.body)
                    .foregroundStyle(.secondary)
                    .multilineTextAlignment(.center)
            }

            VStack(spacing: 10) {
                OnboardingFeatureRow(
                    systemImage: "figure.walk.circle.fill",
                    tint: HavnTheme.safe,
                    title: "Safety-Weighted Routing",
                    subtitle: "Compare alternative routes and see how many nearby danger zones are avoided."
                )
                OnboardingFeatureRow(
                    systemImage: "tram.fill",
                    tint: HavnTheme.brand,
                    title: "Live SL Transit & Alerts",
                    subtitle: "Check subway and commuter departures along with real-time station safety disruptions."
                )
                OnboardingFeatureRow(
                    systemImage: "house.circle.fill",
                    tint: HavnTheme.partner,
                    title: "One-Tap Route Home",
                    subtitle: "Save your Home or Temporary Home in My Page for instant safe navigation from the map."
                )
            }
        }
    }

    private var safetyToolkitPage: some View {
        onboardingScrollContainer {
            heroEmblem(
                primaryIcon: "figure.walk.motion",
                secondaryIcons: [("phone.arrow.down.left.fill", HavnTheme.partner), ("megaphone.fill", HavnTheme.danger)],
                tint: HavnTheme.partner
            )

            VStack(spacing: 10) {
                Text("Discreet Tools When You Need Them")
                    .font(.title.bold())
                    .multilineTextAlignment(.center)

                Text("Keep loved ones updated, exit uncomfortable moments quietly, or alert the community fast.")
                    .font(.body)
                    .foregroundStyle(.secondary)
                    .multilineTextAlignment(.center)
            }

            VStack(spacing: 10) {
                OnboardingFeatureRow(
                    systemImage: "timer",
                    tint: HavnTheme.brand,
                    title: "Walk With Me & Safety Timer",
                    subtitle: "Share your live walk with a Guardian code and disarm safely when you arrive."
                )
                OnboardingFeatureRow(
                    systemImage: "phone.arrow.down.left.fill",
                    tint: HavnTheme.partner,
                    title: "Discreet Fake Call & Shake Trigger",
                    subtitle: "Schedule a realistic incoming call or shake your phone for instant hands-free help."
                )
                OnboardingFeatureRow(
                    systemImage: "mic.fill",
                    tint: HavnTheme.danger,
                    title: "Quick Anonymous Reporting",
                    subtitle: "Pin hazards in seconds—even hands-free with an optional voice memo."
                )
            }
        }
    }

    private var quickSetupPage: some View {
        onboardingScrollContainer {
            heroEmblem(
                primaryIcon: "checkmark.shield.fill",
                secondaryIcons: [("location.fill", HavnTheme.brand), ("bell.badge.fill", HavnTheme.partner)],
                tint: HavnTheme.safe
            )

            VStack(spacing: 10) {
                Text("Set Up Your Safety Net")
                    .font(.title.bold())
                    .multilineTextAlignment(.center)

                Text("Enable permissions so Havn can show nearby hazards and alert you in real time. You can adjust these anytime.")
                    .font(.body)
                    .foregroundStyle(.secondary)
                    .multilineTextAlignment(.center)
            }

            VStack(spacing: 12) {
                OnboardingSetupCard(
                    systemImage: "location.fill",
                    tint: HavnTheme.brand,
                    title: "Location Access",
                    subtitle: "Centers the map on you, calculates safe routes, and triggers proximity warnings.",
                    isCompleted: isLocationGranted,
                    actionLabel: isLocationDenied ? "Settings" : "Enable",
                    completedLabel: "Enabled"
                ) {
                    if isLocationDenied {
                        openSystemSettings()
                    } else {
                        locationManager.requestLocationAuthorization()
                    }
                }

                OnboardingSetupCard(
                    systemImage: "bell.badge.fill",
                    tint: HavnTheme.partner,
                    title: "Safety Notifications",
                    subtitle: "Delivers proximity alerts, live route updates, and Safety Timer check-in reminders.",
                    isCompleted: isNotificationsGranted,
                    actionLabel: isNotificationsDenied ? "Settings" : "Enable",
                    completedLabel: "Enabled",
                    isDisabled: isRequestingNotifications
                ) {
                    if isNotificationsDenied {
                        openSystemSettings()
                    } else {
                        requestNotifications()
                    }
                }

                OnboardingSetupCard(
                    systemImage: "house.and.flag.fill",
                    tint: HavnTheme.safe,
                    title: "Home & Trusted Contacts",
                    subtitle: safetySetupComplete
                        ? "Your Home address and Trusted Contact are ready."
                        : "Add your Home for 1-tap safe routing and a Trusted Contact for Walk With Me.",
                    isCompleted: safetySetupComplete,
                    actionLabel: "Set Up",
                    completedLabel: "Ready"
                ) {
                    onComplete()
                    onOpenMyPage?()
                }
            }

            HStack(spacing: 8) {
                Image(systemName: "phone.fill")
                    .font(.caption.weight(.bold))
                    .foregroundStyle(HavnTheme.danger)
                Text("In an immediate emergency, always call 112.")
                    .font(.caption.weight(.medium))
                    .foregroundStyle(.secondary)
            }
            .padding(.top, 4)
        }
    }

    // MARK: - Subviews

    private var languagePickerCard: some View {
        HStack(spacing: 10) {
            ForEach(AppLanguage.allCases) { language in
                let isSelected = appLanguage == language.rawValue
                Button {
                    withAnimation(.snappy(duration: 0.2)) {
                        appLanguage = language.rawValue
                    }
                } label: {
                    HStack(spacing: 6) {
                        Text(language.flag)
                        Text(language.displayName)
                            .font(.subheadline.weight(.semibold))
                    }
                    .foregroundStyle(isSelected ? .white : .primary)
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 10)
                    .background(
                        RoundedRectangle(cornerRadius: 12, style: .continuous)
                            .fill(isSelected ? AnyShapeStyle(HavnTheme.brand.gradient) : AnyShapeStyle(Color(.secondarySystemGroupedBackground)))
                    )
                    .overlay(
                        RoundedRectangle(cornerRadius: 12, style: .continuous)
                            .strokeBorder(isSelected ? .clear : Color.primary.opacity(0.08), lineWidth: 1)
                    )
                }
                .buttonStyle(.plain)
            }
        }
    }

    private func onboardingScrollContainer<Content: View>(@ViewBuilder content: () -> Content) -> some View {
        ScrollView(showsIndicators: false) {
            VStack(spacing: 20) {
                content()
            }
            .padding(.horizontal, 20)
            .padding(.top, 16)
            .padding(.bottom, 24)
        }
    }

    private func heroEmblem(
        primaryIcon: String,
        secondaryIcons: [(String, Color)],
        tint: Color
    ) -> some View {
        ZStack {
            Circle()
                .fill(tint.opacity(0.12))
                .frame(width: 118, height: 118)

            Circle()
                .fill(tint.gradient)
                .frame(width: 82, height: 82)
                .shadow(color: tint.opacity(0.32), radius: 12, x: 0, y: 6)

            Image(systemName: primaryIcon)
                .font(.system(size: 36, weight: .semibold))
                .foregroundStyle(.white)

            if let first = secondaryIcons.first {
                floatingBadge(icon: first.0, tint: first.1)
                    .offset(x: -50, y: 34)
            }
            if secondaryIcons.count > 1 {
                let second = secondaryIcons[1]
                floatingBadge(icon: second.0, tint: second.1)
                    .offset(x: 50, y: -30)
            }
        }
        .frame(height: 128)
        .accessibilityHidden(true)
    }

    private func floatingBadge(icon: String, tint: Color) -> some View {
        Image(systemName: icon)
            .font(.system(size: 14, weight: .bold))
            .foregroundStyle(tint)
            .frame(width: 34, height: 34)
            .background(Color(.systemBackground), in: Circle())
            .overlay(Circle().strokeBorder(tint.opacity(0.22), lineWidth: 1.5))
            .shadow(color: .black.opacity(0.12), radius: 6, x: 0, y: 3)
    }

    // MARK: - Actions

    private func refreshNotificationStatus() async {
        let settings = await UNUserNotificationCenter.current().notificationSettings()
        notificationStatus = settings.authorizationStatus
    }

    private func requestNotifications() {
        isRequestingNotifications = true
        Task {
            _ = await NotificationService.shared.requestAuthorization()
            await refreshNotificationStatus()
            isRequestingNotifications = false
        }
    }

    private func openSystemSettings() {
        #if canImport(UIKit)
        if let url = URL(string: UIApplication.openSettingsURLString) {
            UIApplication.shared.open(url)
        }
        #endif
    }
}

#Preview("First Launch") {
    OnboardingView(isReplay: false, onComplete: {}, onOpenMyPage: {})
}

#Preview("Replay Mode") {
    OnboardingView(isReplay: true, onComplete: {})
}
