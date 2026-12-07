import Foundation
import CryptoKit
import Observation

/// Errors surfaced by authentication and organization licensing flows.
enum AuthError: LocalizedError, Sendable {
    case notConfigured
    case invalidURL
    case invalidCredentials(String)
    case signInRequired
    case serverError(String)
    case appleTokenMissing

    var errorDescription: String? {
        switch self {
        case .notConfigured:
            return "Cloud authentication is not configured."
        case .invalidURL:
            return "Invalid authentication endpoint URL."
        case .invalidCredentials(let message):
            return message
        case .signInRequired:
            return "Please sign in first to link this membership to your account."
        case .serverError(let message):
            return message
        case .appleTokenMissing:
            return "Apple did not return a valid identity token."
        }
    }
}

/// Manages zero-friction authentication (silent anonymous sessions, Sign in with Apple,
/// Email OTP / Password) and B2B organization memberships via Supabase GoTrue REST API.
@Observable
final class AuthService: @unchecked Sendable {
    static let shared = AuthService()

    var session: AuthSession?
    var profile: UserProfile?
    var isLoading = false
    var errorMessage: String?

    /// Local fallback B2B organization when testing demo partner codes before DB migration.
    private let localDemoOrgNameKey = "havn.localDemoOrgName"
    private let sessionKeychainKey = "supabase_auth_session"
    private let profileCacheKey = "havn.cached_user_profile"

    private let urlSession: URLSession
    private let decoder: JSONDecoder

    /// True when the user has authenticated with a permanent identity (Apple or Email).
    var isSignedIn: Bool {
        guard let session else { return false }
        return !session.isAnonymous
    }

    /// True when any Supabase session (anonymous or signed-in) is available for RLS ownership.
    var hasActiveSession: Bool {
        session != nil
    }

    /// Current authenticated user's UUID string if available.
    var currentUserId: String? {
        session?.userId
    }

    /// User's chosen display name, falling back to email prefix or "Havn Member".
    var displayName: String {
        if let name = profile?.displayName.trimmingCharacters(in: .whitespacesAndNewlines), !name.isEmpty {
            return name
        }
        if let email = session?.email ?? profile?.email, let prefix = email.split(separator: "@").first {
            return String(prefix)
        }
        return isSignedIn ? "Havn Member" : "Guest"
    }

    /// Organization name if the user has an active Campus or Workplace B2B license.
    var activeOrganizationName: String? {
        if let remoteOrg = profile?.organizationName, !remoteOrg.isEmpty {
            return remoteOrg
        }
        return UserDefaults.standard.string(forKey: localDemoOrgNameKey)
    }

    /// Whether the user has earned Verified Reporter status (signed-in account or verified org).
    var isVerifiedReporter: Bool {
        (profile?.isVerifiedReporter ?? false) || isSignedIn
    }

    private init() {
        let config = URLSessionConfiguration.default
        config.timeoutIntervalForRequest = 15
        config.timeoutIntervalForResource = 30
        self.urlSession = URLSession(configuration: config)

        let jsonDecoder = JSONDecoder()
        let fracFormatter = ISO8601DateFormatter()
        fracFormatter.formatOptions = [.withInternetDateTime, .withFractionalSeconds]
        let stdFormatter = ISO8601DateFormatter()
        stdFormatter.formatOptions = [.withInternetDateTime]

        jsonDecoder.dateDecodingStrategy = .custom { decoder in
            let container = try decoder.singleValueContainer()
            let str = try container.decode(String.self)
            if let date = fracFormatter.date(from: str) ?? stdFormatter.date(from: str) {
                return date
            }
            throw DecodingError.dataCorruptedError(in: container, debugDescription: "Invalid date: \(str)")
        }
        self.decoder = jsonDecoder

        // Hydrate cached session and profile synchronously on startup
        self.session = KeychainService.load(AuthSession.self, forKey: sessionKeychainKey)
        if let data = UserDefaults.standard.data(forKey: profileCacheKey),
           let cached = try? jsonDecoder.decode(UserProfile.self, from: data) {
            self.profile = cached
        }
    }

    // MARK: - Startup & Token Management

    /// Restores existing session, refreshes if expired, or attempts silent anonymous auth
    /// so zero-friction users still have an authenticated RLS session when supported.
    func restoreAndEnsureSession() async {
        guard SupabaseConfig.isConfigured else { return }

        if let existing = session {
            if existing.needsRefresh {
                _ = try? await refreshSession(using: existing.refreshToken)
            }
            await refreshProfile()
            return
        }

        // Silently request an anonymous Supabase session (gracefully ignored if disabled in Supabase Auth settings)
        await signInAnonymouslyIfEnabled()
    }

    /// Returns a fresh user JWT access token for authenticated PostgREST / Storage requests, or nil if guest.
    func validAccessToken() async -> String? {
        guard let current = session else { return nil }
        if !current.needsRefresh {
            return current.accessToken
        }
        if let refreshed = try? await refreshSession(using: current.refreshToken) {
            return refreshed.accessToken
        }
        return current.accessToken
    }

    // MARK: - Silent Anonymous Session

    private func signInAnonymouslyIfEnabled() async {
        guard let request = try? makeAuthRequest(
            path: "auth/v1/signup",
            method: "POST",
            bodyDict: [:]
        ) else { return }

        guard let (data, response) = try? await urlSession.data(for: request),
              let http = response as? HTTPURLResponse,
              (200...299).contains(http.statusCode),
              let newSession = parseSession(from: data, forceAnonymous: true) else {
            return
        }

        persistSession(newSession)
        await refreshProfile()
    }

    // MARK: - Sign in with Apple

    /// Generates a cryptographically secure random nonce string for Sign in with Apple.
    static func randomNonceString(length: Int = 32) -> String {
        precondition(length > 0)
        var randomBytes = [UInt8](repeating: 0, count: length)
        let errorCode = SecRandomCopyBytes(kSecRandomDefault, randomBytes.count, &randomBytes)
        if errorCode != errSecSuccess {
            return UUID().uuidString.replacingOccurrences(of: "-", with: "")
        }
        let charset: [Character] = Array("0123456789ABCDEFGHIJKLMNOPQRSTUVXYZabcdefghijklmnopqrstuvwxyz-._")
        return String(randomBytes.map { charset[Int($0) % charset.count] })
    }

    /// Returns the hex-encoded SHA-256 hash of a nonce string for `ASAuthorizationAppleIDRequest.nonce`.
    static func sha256(_ input: String) -> String {
        let inputData = Data(input.utf8)
        let hashedData = SHA256.hash(data: inputData)
        return hashedData.compactMap { String(format: "%02x", $0) }.joined()
    }

    /// Exchanges an Apple identity token for a Supabase Auth session.
    func signInWithApple(idToken: String, rawNonce: String, fullName: String?) async throws {
        isLoading = true
        errorMessage = nil
        defer { isLoading = false }

        let payload: [String: Any] = [
            "provider": "apple",
            "id_token": idToken,
            "nonce": rawNonce
        ]

        let request = try makeAuthRequest(
            path: "auth/v1/token",
            queryItems: [URLQueryItem(name: "grant_type", value: "id_token")],
            method: "POST",
            bodyDict: payload
        )

        let (data, response) = try await urlSession.data(for: request)
        try validateHTTPResponse(response, data: data)

        guard let newSession = parseSession(from: data, forceAnonymous: false) else {
            throw AuthError.serverError("Could not parse session from Sign in with Apple response.")
        }

        persistSession(newSession)
        await refreshProfile()

        if let fullName = fullName?.trimmingCharacters(in: .whitespacesAndNewlines), !fullName.isEmpty {
            try? await updateDisplayName(fullName)
        }
        await claimDomainMembershipIfEligible()
    }

    // MARK: - Email One-Time Passcode (Passwordless — ideal for University / Work Emails)

    /// Sends a 6-digit verification code to the user's email address via Supabase Auth OTP.
    func sendEmailOTP(email: String) async throws {
        let trimmed = email.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        guard trimmed.contains("@"), trimmed.contains(".") else {
            throw AuthError.invalidCredentials("Please enter a valid email address.")
        }

        isLoading = true
        errorMessage = nil
        defer { isLoading = false }

        let request = try makeAuthRequest(
            path: "auth/v1/otp",
            method: "POST",
            bodyDict: [
                "email": trimmed,
                "create_user": true
            ]
        )

        let (data, response) = try await urlSession.data(for: request)
        try validateHTTPResponse(response, data: data)
    }

    /// Verifies a 6-digit email OTP code and establishes a signed-in Supabase session.
    func verifyEmailOTP(email: String, code: String) async throws {
        let trimmedEmail = email.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        let trimmedCode = code.trimmingCharacters(in: .whitespacesAndNewlines)

        guard !trimmedCode.isEmpty else {
            throw AuthError.invalidCredentials("Enter the verification code sent to your email.")
        }

        isLoading = true
        errorMessage = nil
        defer { isLoading = false }

        let request = try makeAuthRequest(
            path: "auth/v1/verify",
            method: "POST",
            bodyDict: [
                "email": trimmedEmail,
                "token": trimmedCode,
                "type": "email"
            ]
        )

        let (data, response) = try await urlSession.data(for: request)
        try validateHTTPResponse(response, data: data)

        guard let newSession = parseSession(from: data, forceAnonymous: false) else {
            throw AuthError.serverError("Verification succeeded, but no session was returned.")
        }

        persistSession(newSession)
        await refreshProfile()
        await claimDomainMembershipIfEligible()
    }

    // MARK: - Email & Password Sign-In / Sign-Up

    func signInWithEmail(email: String, password: String) async throws {
        let trimmedEmail = email.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        guard trimmedEmail.contains("@"), password.count >= 6 else {
            throw AuthError.invalidCredentials("Enter a valid email and a password of at least 6 characters.")
        }

        isLoading = true
        errorMessage = nil
        defer { isLoading = false }

        let request = try makeAuthRequest(
            path: "auth/v1/token",
            queryItems: [URLQueryItem(name: "grant_type", value: "password")],
            method: "POST",
            bodyDict: [
                "email": trimmedEmail,
                "password": password
            ]
        )

        let (data, response) = try await urlSession.data(for: request)
        try validateHTTPResponse(response, data: data)

        guard let newSession = parseSession(from: data, forceAnonymous: false) else {
            throw AuthError.serverError("Could not parse authentication session.")
        }

        persistSession(newSession)
        await refreshProfile()
        await claimDomainMembershipIfEligible()
    }

    /// Creates a new email + password account. Returns true if email confirmation is required before sign-in.
    @discardableResult
    func signUpWithEmail(email: String, password: String, displayName: String) async throws -> Bool {
        let trimmedEmail = email.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        let cleanedName = displayName.trimmingCharacters(in: .whitespacesAndNewlines)

        guard trimmedEmail.contains("@"), password.count >= 6 else {
            throw AuthError.invalidCredentials("Enter a valid email and a password of at least 6 characters.")
        }

        isLoading = true
        errorMessage = nil
        defer { isLoading = false }

        var payload: [String: Any] = [
            "email": trimmedEmail,
            "password": password
        ]
        if !cleanedName.isEmpty {
            payload["data"] = ["display_name": cleanedName, "full_name": cleanedName]
        }

        let request = try makeAuthRequest(
            path: "auth/v1/signup",
            method: "POST",
            bodyDict: payload
        )

        let (data, response) = try await urlSession.data(for: request)
        try validateHTTPResponse(response, data: data)

        if let newSession = parseSession(from: data, forceAnonymous: false) {
            persistSession(newSession)
            await refreshProfile()
            if !cleanedName.isEmpty {
                try? await updateDisplayName(cleanedName)
            }
            await claimDomainMembershipIfEligible()
            return false
        }

        // Supabase returns a user without an access_token when email confirmation is enabled
        return true
    }

    // MARK: - Sign Out

    func signOut() async {
        if let token = session?.accessToken,
           var request = try? makeAuthRequest(path: "auth/v1/logout", method: "POST", bodyDict: nil) {
            request.setValue("Bearer \(token)", forHTTPHeaderField: "Authorization")
            _ = try? await urlSession.data(for: request)
        }

        session = nil
        profile = nil
        errorMessage = nil
        KeychainService.delete(forKey: sessionKeychainKey)
        UserDefaults.standard.removeObject(forKey: profileCacheKey)
        UserDefaults.standard.removeObject(forKey: localDemoOrgNameKey)
    }

    // MARK: - Profile & Entitlement Sync

    /// Fetches the user's profile row from `public.user_profiles` (creating a default local fallback if missing).
    func refreshProfile() async {
        guard SupabaseConfig.isConfigured,
              let userId = session?.userId,
              let token = await validAccessToken() else { return }

        guard var request = try? makeRestRequest(
            path: "rest/v1/user_profiles",
            queryItems: [
                URLQueryItem(name: "select", value: "*"),
                URLQueryItem(name: "id", value: "eq.\(userId)"),
                URLQueryItem(name: "limit", value: "1")
            ],
            method: "GET",
            accessToken: token
        ) else { return }

        request.setValue("application/json", forHTTPHeaderField: "Accept")

        if let (data, response) = try? await urlSession.data(for: request),
           let http = response as? HTTPURLResponse,
           (200...299).contains(http.statusCode),
           let rows = try? decoder.decode([UserProfile].self, from: data),
           let fetched = rows.first {
            persistProfile(fetched)
            return
        }

        // Fallback local representation if migration hasn't created the table yet
        if profile == nil || profile?.id != userId {
            let fallback = UserProfile(
                id: userId,
                email: session?.email,
                displayName: UserDefaults.standard.string(forKey: "walkWithMeDisplayName") ?? "",
                subscriptionTier: activeOrganizationName != nil ? .b2bOrg : .free,
                organizationName: activeOrganizationName,
                isVerifiedReporter: isSignedIn
            )
            persistProfile(fallback)
        }
    }

    /// Updates the user's display name locally and in `public.user_profiles`.
    func updateDisplayName(_ name: String) async throws {
        let cleaned = name.trimmingCharacters(in: .whitespacesAndNewlines)
        UserDefaults.standard.set(cleaned, forKey: "walkWithMeDisplayName")

        if var current = profile {
            current.displayName = cleaned
            persistProfile(current)
        }

        guard let userId = session?.userId, let token = await validAccessToken() else { return }

        let payload: [String: Any] = [
            "id": userId,
            "display_name": cleaned,
            "updated_at": ISO8601DateFormatter().string(from: Date())
        ]
        let body = try JSONSerialization.data(withJSONObject: payload)
        let request = try makeRestRequest(
            path: "rest/v1/user_profiles",
            method: "POST",
            body: body,
            accessToken: token,
            extraHeaders: ["Prefer": "resolution=merge-duplicates"]
        )
        _ = try? await urlSession.data(for: request)
    }

    /// Syncs a verified StoreKit 2 subscription tier to Supabase `public.user_profiles` for cross-platform access.
    func syncSubscriptionTier(_ tier: SubscriptionTier, expiresAt: Date?) async {
        // Never downgrade an active B2B organization license when StoreKit has no personal subscription
        if profile?.subscriptionTier == .b2bOrg && tier == .free {
            return
        }

        if var current = profile {
            current.subscriptionTier = tier
            current.subscriptionExpiresAt = expiresAt
            persistProfile(current)
        }

        guard let userId = session?.userId, let token = await validAccessToken() else { return }

        var payload: [String: Any] = [
            "id": userId,
            "subscription_tier": tier.rawValue,
            "updated_at": ISO8601DateFormatter().string(from: Date())
        ]
        if let expiresAt {
            payload["subscription_expires_at"] = ISO8601DateFormatter().string(from: expiresAt)
        }

        guard let body = try? JSONSerialization.data(withJSONObject: payload),
              let request = try? makeRestRequest(
                path: "rest/v1/user_profiles",
                method: "POST",
                body: body,
                accessToken: token,
                extraHeaders: ["Prefer": "resolution=merge-duplicates"]
              ) else { return }

        _ = try? await urlSession.data(for: request)
    }

    // MARK: - B2B Campus & Corporate Duty of Care Licensing

    /// Redeems a university, student union, or employer access code to unlock a Partner License.
    @discardableResult
    func redeemOrganizationCode(_ code: String) async throws -> OrganizationRedemptionResult {
        let cleaned = code.trimmingCharacters(in: .whitespacesAndNewlines).uppercased()
        guard !cleaned.isEmpty else {
            throw AuthError.invalidCredentials("Please enter your organization access code.")
        }

        isLoading = true
        errorMessage = nil
        defer { isLoading = false }

        // 1. If authenticated with Supabase, validate via secure server RPC first
        if let token = await validAccessToken() {
            let body = try JSONSerialization.data(withJSONObject: ["code_input": cleaned])
            let request = try makeRestRequest(
                path: "rest/v1/rpc/redeem_organization_code",
                method: "POST",
                body: body,
                accessToken: token
            )

            if let (data, response) = try? await urlSession.data(for: request),
               let http = response as? HTTPURLResponse {
                if (200...299).contains(http.statusCode),
                   let results = try? decoder.decode([OrganizationRedemptionResult].self, from: data),
                   let matched = results.first {
                    applyOrganizationLocally(matched)
                    await refreshProfile()
                    return matched
                } else if http.statusCode == 400 || http.statusCode == 403 {
                    let message = parseErrorMessage(from: data) ?? "Invalid or expired organization code."
                    // Fall through to demo codes only if the RPC function does not exist yet on the database
                    if !message.localizedCaseInsensitiveContains("could not find the function") {
                        throw AuthError.serverError(message)
                    }
                }
            }
        }

        // 2. Fallback for local testing of the seeded Swedish partner codes when DB migration isn't run yet
        let demoOrganizations: [String: OrganizationRedemptionResult] = [
            "UPPSALA2026": OrganizationRedemptionResult(
                organizationId: "demo-uppsala-studentkar",
                organizationName: "Uppsala Studentkår",
                organizationType: "university"
            ),
            "KAROLINSKA2026": OrganizationRedemptionResult(
                organizationId: "demo-region-stockholm",
                organizationName: "Region Stockholm Night Staff",
                organizationType: "employer"
            )
        ]

        if let demo = demoOrganizations[cleaned] {
            applyOrganizationLocally(demo)
            return demo
        }

        throw AuthError.invalidCredentials("Organization code \"\(cleaned)\" was not recognized. Check with your university or employer.")
    }

    /// Checks whether the signed-in user's email domain matches an active B2B partner organization.
    func claimDomainMembershipIfEligible() async {
        guard let token = await validAccessToken() else { return }

        guard let request = try? makeRestRequest(
            path: "rest/v1/rpc/claim_domain_membership",
            method: "POST",
            body: Data("{}".utf8),
            accessToken: token
        ) else { return }

        if let (data, response) = try? await urlSession.data(for: request),
           let http = response as? HTTPURLResponse,
           (200...299).contains(http.statusCode),
           let results = try? decoder.decode([OrganizationRedemptionResult].self, from: data),
           let matched = results.first {
            applyOrganizationLocally(matched)
            await refreshProfile()
        }
    }

    /// Removes a locally redeemed organization license (or leaves a partner workspace).
    func leaveOrganization() {
        UserDefaults.standard.removeObject(forKey: localDemoOrgNameKey)
        if var current = profile {
            current.organizationId = nil
            current.organizationName = nil
            if current.subscriptionTier == .b2bOrg {
                current.subscriptionTier = .free
            }
            persistProfile(current)
        }
    }

    // MARK: - Private Networking & Parsing Helpers

    private func applyOrganizationLocally(_ org: OrganizationRedemptionResult) {
        UserDefaults.standard.set(org.organizationName, forKey: localDemoOrgNameKey)
        if var current = profile {
            current.subscriptionTier = .b2bOrg
            current.organizationId = org.organizationId
            current.organizationName = org.organizationName
            persistProfile(current)
        } else {
            let localProfile = UserProfile(
                id: session?.userId ?? "local-member",
                email: session?.email,
                displayName: UserDefaults.standard.string(forKey: "walkWithMeDisplayName") ?? "",
                subscriptionTier: .b2bOrg,
                organizationId: org.organizationId,
                organizationName: org.organizationName,
                isVerifiedReporter: isSignedIn
            )
            persistProfile(localProfile)
        }
    }

    private func refreshSession(using refreshToken: String) async throws -> AuthSession {
        let request = try makeAuthRequest(
            path: "auth/v1/token",
            queryItems: [URLQueryItem(name: "grant_type", value: "refresh_token")],
            method: "POST",
            bodyDict: ["refresh_token": refreshToken]
        )

        let (data, response) = try await urlSession.data(for: request)
        try validateHTTPResponse(response, data: data)

        guard let refreshed = parseSession(from: data, forceAnonymous: nil) else {
            throw AuthError.serverError("Failed to refresh authentication session.")
        }
        persistSession(refreshed)
        return refreshed
    }

    private func makeAuthRequest(
        path: String,
        queryItems: [URLQueryItem]? = nil,
        method: String,
        bodyDict: [String: Any]?
    ) throws -> URLRequest {
        guard SupabaseConfig.isConfigured, let baseURL = SupabaseConfig.projectURL else {
            throw AuthError.notConfigured
        }

        var components = URLComponents(url: baseURL.appendingPathComponent(path), resolvingAgainstBaseURL: true)
        if let queryItems, !queryItems.isEmpty {
            components?.queryItems = queryItems
        }
        guard let url = components?.url else {
            throw AuthError.invalidURL
        }

        var request = URLRequest(url: url)
        request.httpMethod = method
        request.setValue(SupabaseConfig.anonKey, forHTTPHeaderField: "apikey")
        request.setValue("Bearer \(SupabaseConfig.anonKey)", forHTTPHeaderField: "Authorization")
        request.setValue("application/json", forHTTPHeaderField: "Content-Type")

        if let bodyDict {
            request.httpBody = try JSONSerialization.data(withJSONObject: bodyDict)
        }
        return request
    }

    private func makeRestRequest(
        path: String,
        queryItems: [URLQueryItem]? = nil,
        method: String,
        body: Data? = nil,
        accessToken: String,
        extraHeaders: [String: String] = [:]
    ) throws -> URLRequest {
        guard SupabaseConfig.isConfigured, let baseURL = SupabaseConfig.projectURL else {
            throw AuthError.notConfigured
        }

        var components = URLComponents(url: baseURL.appendingPathComponent(path), resolvingAgainstBaseURL: true)
        if let queryItems, !queryItems.isEmpty {
            components?.queryItems = queryItems
        }
        guard let url = components?.url else {
            throw AuthError.invalidURL
        }

        var request = URLRequest(url: url)
        request.httpMethod = method
        request.setValue(SupabaseConfig.anonKey, forHTTPHeaderField: "apikey")
        request.setValue("Bearer \(accessToken)", forHTTPHeaderField: "Authorization")
        request.setValue("application/json", forHTTPHeaderField: "Content-Type")
        for (k, v) in extraHeaders {
            request.setValue(v, forHTTPHeaderField: k)
        }
        request.httpBody = body
        return request
    }

    private func validateHTTPResponse(_ response: URLResponse, data: Data) throws {
        guard let http = response as? HTTPURLResponse else {
            throw AuthError.serverError("Invalid server response.")
        }
        guard (200...299).contains(http.statusCode) else {
            let message = parseErrorMessage(from: data) ?? "Authentication request failed (\(http.statusCode))."
            throw AuthError.serverError(message)
        }
    }

    private func parseErrorMessage(from data: Data) -> String? {
        guard let json = try? JSONSerialization.jsonObject(with: data) as? [String: Any] else {
            return String(data: data, encoding: .utf8)
        }
        return (json["msg"] as? String)
            ?? (json["error_description"] as? String)
            ?? (json["message"] as? String)
            ?? (json["error"] as? String)
    }

    private func parseSession(from data: Data, forceAnonymous: Bool?) -> AuthSession? {
        guard let json = try? JSONSerialization.jsonObject(with: data) as? [String: Any],
              let accessToken = json["access_token"] as? String,
              let refreshToken = json["refresh_token"] as? String,
              let userDict = json["user"] as? [String: Any],
              let userId = userDict["id"] as? String else {
            return nil
        }

        let expiresIn = (json["expires_in"] as? Double) ?? 3600
        let expiresAt: Date
        if let unixExpiry = json["expires_at"] as? Double {
            expiresAt = Date(timeIntervalSince1970: unixExpiry)
        } else {
            expiresAt = Date().addingTimeInterval(expiresIn)
        }

        let email = userDict["email"] as? String
        let serverIsAnon = (userDict["is_anonymous"] as? Bool) ?? (email == nil || email?.isEmpty == true)
        let isAnon = forceAnonymous ?? serverIsAnon

        return AuthSession(
            accessToken: accessToken,
            refreshToken: refreshToken,
            expiresAt: expiresAt,
            userId: userId,
            email: email,
            isAnonymous: isAnon
        )
    }

    private func persistSession(_ newSession: AuthSession) {
        session = newSession
        KeychainService.save(newSession, forKey: sessionKeychainKey)
    }

    private func persistProfile(_ updated: UserProfile) {
        profile = updated
        if let encoded = try? JSONEncoder().encode(updated) {
            UserDefaults.standard.set(encoded, forKey: profileCacheKey)
        }
    }
}
