import SwiftUI
import StoreKit

/// Unified membership screen for B2C "Trygghet Plus" (StoreKit 2), B2B University & Workplace
/// Duty of Care access codes, and account management.
struct MembershipSheet: View {
    @Environment(\.dismiss) private var dismiss

    @State private var authService = AuthService.shared
    @State private var subscriptionService = SubscriptionService.shared

    @State private var organizationCodeInput = ""
    @State private var orgStatusMessage: String?
    @State private var orgStatusIsError = false
    @State private var isPresentingAuthSheet = false
    @State private var editableDisplayName = ""
    @State private var didSaveName = false

    private var effectiveTier: SubscriptionTier {
        subscriptionService.effectiveTier
    }

    var body: some View {
        NavigationStack {
            Form {
                statusHeaderSection
                benefitsSection
                if effectiveTier != .b2bOrg {
                    plansSection
                }
                organizationAccessSection
                accountSection
            }
            .navigationTitle("Membership & Access")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button("Done") {
                        dismiss()
                    }
                }
            }
            .sheet(isPresented: $isPresentingAuthSheet) {
                AuthSheet()
            }
            .task {
                editableDisplayName = authService.profile?.displayName ?? UserDefaults.standard.string(forKey: "walkWithMeDisplayName") ?? ""
                if subscriptionService.products.isEmpty {
                    await subscriptionService.loadProducts()
                }
            }
        }
        .presentationDragIndicator(.visible)
    }

    // MARK: - Sections

    private var statusHeaderSection: some View {
        Section {
            VStack(alignment: .leading, spacing: 10) {
                HStack {
                    MembershipBadge(tier: effectiveTier)
                    Spacer()
                    if authService.isVerifiedReporter {
                        Label("Verified Reporter", systemImage: "checkmark.seal.fill")
                            .font(.caption.weight(.semibold))
                            .foregroundStyle(.teal)
                    }
                }

                if let orgName = authService.activeOrganizationName, effectiveTier == .b2bOrg {
                    Text("Covered by \(orgName)")
                        .font(.headline)
                    Text("Your organization sponsors full Trygghet Plus access at no personal cost.")
                        .font(.caption)
                        .foregroundStyle(.secondary)
                } else if effectiveTier == .pro {
                    Text("Trygghet Plus is Active")
                        .font(.headline)
                    if let expires = subscriptionService.storeKitExpirationDate ?? authService.profile?.subscriptionExpiresAt {
                        Text("Renews or expires \(expires, style: .date).")
                            .font(.caption)
                            .foregroundStyle(.secondary)
                    }
                } else {
                    Text("Upgrade to Trygghet Plus")
                        .font(.headline)
                    Text("Core personal safety — live incident map, Swedish Police feed, reporting & local timer — is always free.")
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }
            }
            .padding(.vertical, 4)
        }
    }

    private var benefitsSection: some View {
        Section("Included with Trygghet Plus & Partner Licenses") {
            ForEach(PremiumFeature.allCases) { feature in
                PremiumBenefitRow(
                    feature: feature,
                    tint: effectiveTier == .b2bOrg ? .indigo : .teal
                )
            }
        }
    }

    private var plansSection: some View {
        Section(
            header: Text("Personal Plans (App Store)"),
            footer: Text("Subscriptions are billed via Apple ID and can be cancelled anytime in iOS Settings.")
        ) {
            planRow(
                id: .annual,
                badge: "Save 33%",
                subtitle: "Best value for year-round peace of mind"
            )

            planRow(
                id: .monthly,
                badge: nil,
                subtitle: "Flexible monthly membership"
            )

            Button {
                Task { await subscriptionService.restorePurchases() }
            } label: {
                Label("Restore Purchases", systemImage: "arrow.clockwise")
                    .font(.subheadline)
                    .foregroundStyle(.teal)
            }
            .disabled(subscriptionService.isPurchasing)

            if let status = subscriptionService.statusMessage {
                Text(status)
                    .font(.caption)
                    .foregroundStyle(.secondary)
            }
        }
    }

    private func planRow(id: SubscriptionService.ProductID, badge: String?, subtitle: String) -> some View {
        let storeProduct = subscriptionService.product(for: id)
        let isCurrent = subscriptionService.activeStoreKitProductID == id.rawValue

        return HStack(spacing: 12) {
            VStack(alignment: .leading, spacing: 3) {
                HStack(spacing: 6) {
                    Text(storeProduct?.displayName ?? id.fallbackTitle)
                        .font(.subheadline.weight(.semibold))

                    if let badge {
                        Text(badge)
                            .font(.caption2.bold())
                            .foregroundStyle(.white)
                            .padding(.horizontal, 6)
                            .padding(.vertical, 2)
                            .background(Color.teal, in: Capsule())
                    }
                }

                Text(subtitle)
                    .font(.caption)
                    .foregroundStyle(.secondary)
            }

            Spacer()

            if isCurrent {
                Label("Active", systemImage: "checkmark.circle.fill")
                    .font(.caption.bold())
                    .foregroundStyle(.green)
            } else {
                Button {
                    if let storeProduct {
                        Task { await subscriptionService.purchase(storeProduct) }
                    } else {
                        subscriptionService.statusMessage = "App Store products will activate once linked in App Store Connect or a local StoreKit configuration."
                    }
                } label: {
                    if subscriptionService.isPurchasing {
                        ProgressView()
                    } else {
                        Text(storeProduct?.displayPrice ?? id.fallbackPrice)
                            .font(.caption.bold())
                    }
                }
                .buttonStyle(.borderedProminent)
                .tint(.teal)
                .disabled(subscriptionService.isPurchasing)
            }
        }
        .padding(.vertical, 2)
    }

    private var organizationAccessFooter: LocalizedStringKey {
        #if DEBUG
        "Partner universities, student unions, and employers provide Havn at zero cost. Sign in with your campus/work email or enter your access code (demo: UPPSALA2026 or KAROLINSKA2026)."
        #else
        "Partner universities, student unions, and employers provide Havn at zero cost. Sign in with your campus or work email, or enter your organization's access code."
        #endif
    }

    private var organizationAccessSection: some View {
        Section(
            header: Text("University & Employer Access (B2B)"),
            footer: Text(organizationAccessFooter)
        ) {
            if let orgName = authService.activeOrganizationName {
                HStack {
                    Label(orgName, systemImage: "building.2.fill")
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(.indigo)
                    Spacer()
                    Text("Active")
                        .font(.caption.bold())
                        .foregroundStyle(.green)
                }

                Button(role: .destructive) {
                    authService.leaveOrganization()
                    orgStatusMessage = nil
                } label: {
                    Text("Remove Organization License")
                }
            } else {
                HStack(spacing: 8) {
                    TextField("Access code (e.g. UPPSALA2026)", text: $organizationCodeInput)
                        .textInputAutocapitalization(.characters)
                        .autocorrectionDisabled()

                    Button("Redeem") {
                        Task { await redeemCode() }
                    }
                    .buttonStyle(.borderedProminent)
                    .tint(.indigo)
                    .disabled(authService.isLoading || organizationCodeInput.trimmingCharacters(in: .whitespaces).isEmpty)
                }
            }

            if let orgStatusMessage {
                Label(orgStatusMessage, systemImage: orgStatusIsError ? "exclamationmark.triangle.fill" : "checkmark.circle.fill")
                    .font(.caption)
                    .foregroundStyle(orgStatusIsError ? .red : .green)
            }
        }
    }

    private var accountSection: some View {
        Section("Account") {
            if authService.isSignedIn {
                if let email = authService.session?.email ?? authService.profile?.email {
                    LabeledContent("Signed in as", value: email)
                }

                HStack {
                    TextField("Display name", text: $editableDisplayName)
                        .textContentType(.name)
                    Button(didSaveName ? "Saved" : "Save") {
                        Task {
                            try? await authService.updateDisplayName(editableDisplayName)
                            withAnimation { didSaveName = true }
                            try? await Task.sleep(for: .seconds(2))
                            withAnimation { didSaveName = false }
                        }
                    }
                    .buttonStyle(.bordered)
                    .tint(didSaveName ? .green : .teal)
                }

                Button(role: .destructive) {
                    Task {
                        await authService.signOut()
                    }
                } label: {
                    Label("Sign Out", systemImage: "rectangle.portrait.and.arrow.right")
                }
            } else {
                Button {
                    isPresentingAuthSheet = true
                } label: {
                    Label("Sign In or Create Account", systemImage: "person.badge.key.fill")
                        .foregroundStyle(.teal)
                }
            }
        }
    }

    // MARK: - Actions

    private func redeemCode() async {
        orgStatusMessage = nil
        do {
            let result = try await authService.redeemOrganizationCode(organizationCodeInput)
            organizationCodeInput = ""
            orgStatusIsError = false
            orgStatusMessage = "Unlocked Partner License via \(result.organizationName)!"
        } catch {
            orgStatusIsError = true
            orgStatusMessage = error.localizedDescription
        }
    }
}

#Preview {
    MembershipSheet()
}
