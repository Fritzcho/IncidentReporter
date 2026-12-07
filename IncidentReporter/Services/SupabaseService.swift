import Foundation
import CoreLocation
import UIKit

/// Network errors specific to Supabase operations.
enum SupabaseError: LocalizedError, Sendable {
    case notConfigured
    case invalidURL
    case networkError(String)
    case serverError(statusCode: Int, message: String)
    case decodingError(String)

    var errorDescription: String? {
        switch self {
        case .notConfigured:
            return "Supabase credentials have not been configured yet."
        case .invalidURL:
            return "Invalid Supabase Project URL."
        case .networkError(let msg):
            return "Network request failed: \(msg)"
        case .serverError(let code, let msg):
            return "Supabase server returned \(code): \(msg)"
        case .decodingError(let msg):
            return "Failed to parse Supabase response: \(msg)"
        }
    }
}

/// Verification vote types for community hazard pins.
enum VerificationVoteType: String, Codable, Sendable {
    case stillThere = "still_there"
    case safeNow = "safe_now"
}

/// Remote Data Transfer Object for Supabase `incidents` table.
struct RemoteIncidentDTO: Codable, Identifiable, Sendable {
    let id: UUID
    let externalId: String?
    let isPoliceReport: Bool
    let title: String
    let details: String
    let latitude: Double
    let longitude: Double
    let category: String
    let severity: String
    let reportedBy: String
    let audioFileURL: String?
    let audioDurationSeconds: Double?
    let stillThereCount: Int
    let safeNowCount: Int
    let createdAt: Date

    enum CodingKeys: String, CodingKey {
        case id
        case externalId = "external_id"
        case isPoliceReport = "is_police_report"
        case title
        case details
        case latitude
        case longitude
        case category
        case severity
        case reportedBy = "reported_by"
        case audioFileURL = "audio_file_url"
        case audioDurationSeconds = "audio_duration_seconds"
        case stillThereCount = "still_there_count"
        case safeNowCount = "safe_now_count"
        case createdAt = "created_at"
    }
}

/// Remote DTO for active "Walk With Me" live tracking sessions.
struct RemoteActiveWalkDTO: Codable, Identifiable, Equatable, Sendable {
    let id: UUID
    let shareCode: String
    let userDisplayName: String
    let destinationNote: String?
    let targetEndTime: Date?
    let currentLatitude: Double?
    let currentLongitude: Double?
    let status: String
    let createdAt: Date
    let updatedAt: Date

    var coordinate: CLLocationCoordinate2D? {
        guard let currentLatitude, let currentLongitude else { return nil }
        return CLLocationCoordinate2D(latitude: currentLatitude, longitude: currentLongitude)
    }

    enum CodingKeys: String, CodingKey {
        case id
        case shareCode = "share_code"
        case userDisplayName = "user_display_name"
        case destinationNote = "destination_note"
        case targetEndTime = "target_end_time"
        case currentLatitude = "current_latitude"
        case currentLongitude = "current_longitude"
        case status
        case createdAt = "created_at"
        case updatedAt = "updated_at"
    }
}

/// Service handling REST and Storage communication with Supabase.
final class SupabaseService: @unchecked Sendable {
    static let shared = SupabaseService()

    private let session: URLSession
    private let jsonDecoder: JSONDecoder
    private let jsonEncoder: JSONEncoder

    private init() {
        let config = URLSessionConfiguration.default
        config.timeoutIntervalForRequest = 15
        config.timeoutIntervalForResource = 30
        self.session = URLSession(configuration: config)

        let decoder = JSONDecoder()
        let formatterWithFractional = ISO8601DateFormatter()
        formatterWithFractional.formatOptions = [.withInternetDateTime, .withFractionalSeconds]
        let standardFormatter = ISO8601DateFormatter()
        standardFormatter.formatOptions = [.withInternetDateTime]

        decoder.dateDecodingStrategy = .custom { decoder in
            let container = try decoder.singleValueContainer()
            let dateString = try container.decode(String.self)
            if let date = formatterWithFractional.date(from: dateString) ?? standardFormatter.date(from: dateString) {
                return date
            }
            throw DecodingError.dataCorruptedError(in: container, debugDescription: "Invalid ISO8601 date: \(dateString)")
        }
        self.jsonDecoder = decoder

        let encoder = JSONEncoder()
        encoder.dateEncodingStrategy = .iso8601
        self.jsonEncoder = encoder
    }

    /// Stable unique device identifier for anonymous rate limiting and vote deduping.
    var deviceIdentifier: String {
        let key = "havn.device_installation_id"
        if let existing = UserDefaults.standard.string(forKey: key) {
            return existing
        }
        let newId = UIDevice.current.identifierForVendor?.uuidString ?? UUID().uuidString
        UserDefaults.standard.set(newId, forKey: key)
        return newId
    }

    // MARK: - Request Builder

    private func makeRequest(
        path: String,
        method: String = "GET",
        queryItems: [URLQueryItem]? = nil,
        body: Data? = nil,
        extraHeaders: [String: String] = [:]
    ) async throws -> URLRequest {
        guard SupabaseConfig.isConfigured, let baseURL = SupabaseConfig.projectURL else {
            throw SupabaseError.notConfigured
        }

        var components = URLComponents(url: baseURL.appendingPathComponent(path), resolvingAgainstBaseURL: true)
        if let queryItems, !queryItems.isEmpty {
            components?.queryItems = queryItems
        }

        guard let finalURL = components?.url else {
            throw SupabaseError.invalidURL
        }

        // Prefer the active Supabase Auth JWT (anonymous or signed-in) so RLS policies recognize auth.uid()
        let bearerToken = await AuthService.shared.validAccessToken() ?? SupabaseConfig.anonKey

        var request = URLRequest(url: finalURL)
        request.httpMethod = method
        request.setValue(SupabaseConfig.anonKey, forHTTPHeaderField: "apikey")
        request.setValue("Bearer \(bearerToken)", forHTTPHeaderField: "Authorization")
        request.setValue("application/json", forHTTPHeaderField: "Content-Type")

        for (k, v) in extraHeaders {
            request.setValue(v, forHTTPHeaderField: k)
        }

        request.httpBody = body
        return request
    }

    // MARK: - Incidents API

    /// Publishes a crowdsourced community report to Supabase.
    func publishIncident(_ incident: Incident, remoteAudioURL: URL? = nil) async throws {
        guard SupabaseConfig.isConfigured else { return }

        var payload: [String: Any] = [
            "id": incident.id.uuidString,
            "external_id": incident.externalId as Any,
            "is_police_report": incident.isPoliceReport,
            "title": incident.title,
            "details": incident.details,
            "latitude": incident.latitude,
            "longitude": incident.longitude,
            "category": incident.category.rawValue,
            "severity": incident.severity.rawValue,
            "reported_by": incident.reportedBy,
            "audio_file_url": remoteAudioURL?.absoluteString as Any,
            "audio_duration_seconds": incident.audioDurationSeconds as Any,
            "created_at": ISO8601DateFormatter().string(from: incident.timestamp)
        ]

        if let ownerId = AuthService.shared.currentUserId {
            payload["owner_id"] = ownerId
        }
        if AuthService.shared.isVerifiedReporter && incident.reportedBy != "Anonymous" {
            payload["is_verified_report"] = true
        }

        let body = try JSONSerialization.data(withJSONObject: payload.compactMapValues { $0 })
        let request = try await makeRequest(
            path: "rest/v1/incidents",
            method: "POST",
            body: body,
            extraHeaders: ["Prefer": "resolution=merge-duplicates"]
        )

        let (data, response) = try await session.data(for: request)
        guard let httpResponse = response as? HTTPURLResponse else {
            throw SupabaseError.networkError("Invalid response type")
        }

        guard (200...299).contains(httpResponse.statusCode) else {
            let msg = String(data: data, encoding: .utf8) ?? "Unknown server response"
            throw SupabaseError.serverError(statusCode: httpResponse.statusCode, message: msg)
        }
    }

    /// Fetches recent active incidents from Supabase within the time decay threshold.
    func fetchIncidents(hoursAgo: Int = 24) async throws -> [RemoteIncidentDTO] {
        guard SupabaseConfig.isConfigured else { return [] }

        let cutoffDate = Date().addingTimeInterval(-Double(hoursAgo) * 3600)
        let cutoffISO = ISO8601DateFormatter().string(from: cutoffDate)

        let queryItems = [
            URLQueryItem(name: "select", value: "*"),
            URLQueryItem(name: "created_at", value: "gte.\(cutoffISO)"),
            URLQueryItem(name: "order", value: "created_at.desc"),
            URLQueryItem(name: "limit", value: "100")
        ]

        let request = try await makeRequest(path: "rest/v1/incidents", queryItems: queryItems)
        let (data, response) = try await session.data(for: request)

        guard let httpResponse = response as? HTTPURLResponse else {
            throw SupabaseError.networkError("Invalid response type")
        }

        guard (200...299).contains(httpResponse.statusCode) else {
            let msg = String(data: data, encoding: .utf8) ?? "Unknown error"
            throw SupabaseError.serverError(statusCode: httpResponse.statusCode, message: msg)
        }

        do {
            return try jsonDecoder.decode([RemoteIncidentDTO].self, from: data)
        } catch {
            throw SupabaseError.decodingError(error.localizedDescription)
        }
    }

    // MARK: - Community Verification ("Still There?" / "Safe Now")

    /// Submits a verification vote from the current device for an incident pin.
    func voteVerification(incidentId: UUID, vote: VerificationVoteType) async throws {
        guard SupabaseConfig.isConfigured else { return }

        let payload: [String: Any] = [
            "incident_id": incidentId.uuidString,
            "device_id": deviceIdentifier,
            "vote_type": vote.rawValue
        ]

        let body = try JSONSerialization.data(withJSONObject: payload)
        let request = try await makeRequest(
            path: "rest/v1/incident_verifications",
            method: "POST",
            body: body,
            extraHeaders: ["Prefer": "resolution=merge-duplicates"]
        )

        let (data, response) = try await session.data(for: request)
        guard let httpResponse = response as? HTTPURLResponse else {
            throw SupabaseError.networkError("Invalid response type")
        }

        guard (200...299).contains(httpResponse.statusCode) else {
            let msg = String(data: data, encoding: .utf8) ?? "Unknown error"
            throw SupabaseError.serverError(statusCode: httpResponse.statusCode, message: msg)
        }
    }

    // MARK: - Voice Memo Storage

    /// Uploads an audio voice memo file to Supabase Storage bucket `voice-memos`.
    func uploadVoiceMemo(fileURL: URL, fileName: String) async throws -> URL? {
        guard SupabaseConfig.isConfigured, let baseURL = SupabaseConfig.projectURL else {
            return nil
        }

        let audioData = try Data(contentsOf: fileURL)
        let storagePath = "storage/v1/object/voice-memos/\(fileName)"

        var request = try await makeRequest(
            path: storagePath,
            method: "POST",
            body: audioData,
            extraHeaders: [
                "Content-Type": "audio/m4a",
                "x-upsert": "true"
            ]
        )
        request.setValue("audio/m4a", forHTTPHeaderField: "Content-Type")

        let (data, response) = try await session.data(for: request)
        guard let httpResponse = response as? HTTPURLResponse, (200...299).contains(httpResponse.statusCode) else {
            let msg = String(data: data, encoding: .utf8) ?? "Storage upload error"
            throw SupabaseError.serverError(statusCode: (response as? HTTPURLResponse)?.statusCode ?? 500, message: msg)
        }

        // Return public asset URL
        let publicURL = baseURL
            .appendingPathComponent("storage/v1/object/public/voice-memos")
            .appendingPathComponent(fileName)
        return publicURL
    }

    // MARK: - "Walk With Me" Live Tracking API

    /// Creates an active walk session and returns the shareable tracking details.
    func createActiveWalk(
        shareCode: String,
        userDisplayName: String,
        destinationNote: String?,
        targetEndTime: Date?,
        coordinate: CLLocationCoordinate2D
    ) async throws {
        guard SupabaseConfig.isConfigured else { return }

        var payload: [String: Any] = [
            "share_code": shareCode,
            "user_display_name": userDisplayName,
            "current_latitude": coordinate.latitude,
            "current_longitude": coordinate.longitude,
            "status": "active"
        ]

        if let destinationNote, !destinationNote.isEmpty {
            payload["destination_note"] = destinationNote
        }
        if let targetEndTime {
            payload["target_end_time"] = ISO8601DateFormatter().string(from: targetEndTime)
        }
        if let ownerId = AuthService.shared.currentUserId {
            payload["owner_id"] = ownerId
        }

        let body = try JSONSerialization.data(withJSONObject: payload)
        let request = try await makeRequest(
            path: "rest/v1/active_walks",
            method: "POST",
            body: body,
            extraHeaders: ["Prefer": "resolution=merge-duplicates"]
        )

        let (_, response) = try await session.data(for: request)
        guard let httpResponse = response as? HTTPURLResponse, (200...299).contains(httpResponse.statusCode) else {
            throw SupabaseError.networkError("Failed to initialize walk session on Supabase.")
        }
    }

    /// Broadcasts updated GPS coordinates for an active walk session.
    func updateWalkLocation(shareCode: String, coordinate: CLLocationCoordinate2D) async throws {
        guard SupabaseConfig.isConfigured else { return }

        let payload: [String: Any] = [
            "current_latitude": coordinate.latitude,
            "current_longitude": coordinate.longitude,
            "updated_at": ISO8601DateFormatter().string(from: Date())
        ]

        let body = try JSONSerialization.data(withJSONObject: payload)
        let queryItems = [URLQueryItem(name: "share_code", value: "eq.\(shareCode)")]
        let request = try await makeRequest(
            path: "rest/v1/active_walks",
            method: "PATCH",
            queryItems: queryItems,
            body: body
        )

        _ = try? await session.data(for: request)
    }

    /// Updates the target end time for an active walk session (e.g., when adding 5 minutes).
    func updateWalkEndTime(shareCode: String, targetEndTime: Date) async throws {
        guard SupabaseConfig.isConfigured else { return }

        let payload: [String: Any] = [
            "target_end_time": ISO8601DateFormatter().string(from: targetEndTime),
            "updated_at": ISO8601DateFormatter().string(from: Date())
        ]

        let body = try JSONSerialization.data(withJSONObject: payload)
        let queryItems = [URLQueryItem(name: "share_code", value: "eq.\(shareCode)")]
        let request = try await makeRequest(
            path: "rest/v1/active_walks",
            method: "PATCH",
            queryItems: queryItems,
            body: body
        )

        _ = try? await session.data(for: request)
    }

    /// Concludes an active walk session (either .completed or .alarm_escalated).
    func completeWalk(shareCode: String, status: String = "completed") async throws {
        guard SupabaseConfig.isConfigured else { return }

        let payload: [String: Any] = [
            "status": status,
            "updated_at": ISO8601DateFormatter().string(from: Date())
        ]

        let body = try JSONSerialization.data(withJSONObject: payload)
        let queryItems = [URLQueryItem(name: "share_code", value: "eq.\(shareCode)")]
        let request = try await makeRequest(
            path: "rest/v1/active_walks",
            method: "PATCH",
            queryItems: queryItems,
            body: body
        )

        _ = try? await session.data(for: request)
    }

    /// Fetches the current status and coordinates of a live walk session by its share code.
    func fetchActiveWalk(shareCode: String) async throws -> RemoteActiveWalkDTO? {
        guard SupabaseConfig.isConfigured else { return nil }

        let cleaned = shareCode.trimmingCharacters(in: .whitespacesAndNewlines).uppercased()
        guard !cleaned.isEmpty else { return nil }

        let queryItems = [
            URLQueryItem(name: "select", value: "*"),
            URLQueryItem(name: "share_code", value: "eq.\(cleaned)"),
            URLQueryItem(name: "order", value: "created_at.desc"),
            URLQueryItem(name: "limit", value: "1")
        ]

        let request = try await makeRequest(path: "rest/v1/active_walks", queryItems: queryItems)
        let (data, response) = try await session.data(for: request)

        guard let httpResponse = response as? HTTPURLResponse else {
            throw SupabaseError.networkError("Invalid response type")
        }

        guard (200...299).contains(httpResponse.statusCode) else {
            let msg = String(data: data, encoding: .utf8) ?? "Unknown error"
            throw SupabaseError.serverError(statusCode: httpResponse.statusCode, message: msg)
        }

        do {
            let results = try jsonDecoder.decode([RemoteActiveWalkDTO].self, from: data)
            return results.first
        } catch {
            throw SupabaseError.decodingError(error.localizedDescription)
        }
    }
}
