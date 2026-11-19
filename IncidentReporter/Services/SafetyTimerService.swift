import Foundation
import LocalAuthentication
import AudioToolbox
import CoreLocation
import UIKit
import Observation

/// Manages the Safety Timer ("Walk With Me" check-in deadline), live Guardian location sharing,
/// biometric disarming, and emergency escalation.
@Observable
final class SafetyTimerService: @unchecked Sendable {
    static let shared = SafetyTimerService()

    enum State: Equatable {
        case idle
        case running
        case expiringSoon
        case escalated
    }

    var state: State = .idle
    var remainingSeconds: Int = 0
    var totalDurationSeconds: Int = 0
    var destinationNote: String = ""
    var endTime: Date? = nil
    var authErrorMessage: String? = nil

    // "Walk With Me" Live Guardian Sharing State
    var shareCode: String? = nil
    var isSharingLiveWalk: Bool = false
    var userDisplayName: String = ""
    var lastBroadcastLocation: CLLocation? = nil
    var lastBroadcastDate: Date? = nil

    private var timer: Timer?
    private var alarmTimer: Timer?

    private let endTimeKey = "safetyTimer.endTime"
    private let totalDurationKey = "safetyTimer.totalDuration"
    private let destinationKey = "safetyTimer.destination"
    private let shareCodeKey = "safetyTimer.shareCode"
    private let isSharingLiveKey = "safetyTimer.isSharingLive"
    private let userDisplayNameKey = "safetyTimer.userDisplayName"

    var isActive: Bool {
        state != .idle
    }

    var formattedRemainingTime: String {
        let mins = remainingSeconds / 60
        let secs = remainingSeconds % 60
        return String(format: "%02d:%02d", mins, secs)
    }

    var progress: Double {
        guard totalDurationSeconds > 0 else { return 0 }
        let elapsed = Double(totalDurationSeconds - remainingSeconds)
        return min(1.0, max(0.0, elapsed / Double(totalDurationSeconds)))
    }

    private init() {
        restorePersistedTimerIfNeeded()
    }

    /// Generates a short human-readable walk sharing code (e.g. "HAVN-4829").
    private static func generateShareCode() -> String {
        let alphabet = Array("23456789ABCDEFGHJKLMNPQRSTUVWXYZ")
        let suffix = String((0..<4).compactMap { _ in alphabet.randomElement() })
        return "HAVN-\(suffix)"
    }

    func startTimer(
        minutes: Int,
        destination: String = "",
        shareLiveWalk: Bool = true,
        displayName: String = "",
        initialLocation: CLLocation? = nil
    ) {
        let seconds = max(60, minutes * 60)
        let targetDate = Date().addingTimeInterval(TimeInterval(seconds))

        totalDurationSeconds = seconds
        remainingSeconds = seconds
        destinationNote = destination.trimmingCharacters(in: .whitespacesAndNewlines)
        endTime = targetDate
        authErrorMessage = nil
        state = .running

        let cleanedName = displayName.trimmingCharacters(in: .whitespacesAndNewlines)
        userDisplayName = cleanedName.isEmpty ? UIDevice.current.name : cleanedName
        isSharingLiveWalk = shareLiveWalk

        if shareLiveWalk {
            let code = Self.generateShareCode()
            shareCode = code
            let coordinate = initialLocation?.coordinate ?? CLLocationCoordinate2D(latitude: 59.3326, longitude: 18.0649)
            lastBroadcastLocation = initialLocation
            lastBroadcastDate = Date()

            let nameForSession = userDisplayName
            let destForSession = destinationNote
            Task {
                try? await SupabaseService.shared.createActiveWalk(
                    shareCode: code,
                    userDisplayName: nameForSession,
                    destinationNote: destForSession,
                    targetEndTime: targetDate,
                    coordinate: coordinate
                )
            }
        } else {
            shareCode = nil
            lastBroadcastLocation = nil
            lastBroadcastDate = nil
        }

        UserDefaults.standard.set(targetDate.timeIntervalSince1970, forKey: endTimeKey)
        UserDefaults.standard.set(seconds, forKey: totalDurationKey)
        UserDefaults.standard.set(destinationNote, forKey: destinationKey)
        UserDefaults.standard.set(shareCode, forKey: shareCodeKey)
        UserDefaults.standard.set(isSharingLiveWalk, forKey: isSharingLiveKey)
        UserDefaults.standard.set(userDisplayName, forKey: userDisplayNameKey)

        NotificationService.shared.scheduleSafetyTimerNotifications(
            durationSeconds: TimeInterval(seconds),
            destinationNote: destinationNote
        )

        startTicking()
    }

    func addFiveMinutes() {
        guard let currentEnd = endTime, state == .running || state == .expiringSoon else { return }
        let newEnd = currentEnd.addingTimeInterval(300)
        endTime = newEnd
        totalDurationSeconds += 300
        remainingSeconds = max(0, Int(newEnd.timeIntervalSinceNow))
        state = remainingSeconds <= 120 ? .expiringSoon : .running

        UserDefaults.standard.set(newEnd.timeIntervalSince1970, forKey: endTimeKey)
        UserDefaults.standard.set(totalDurationSeconds, forKey: totalDurationKey)

        NotificationService.shared.scheduleSafetyTimerNotifications(
            durationSeconds: TimeInterval(remainingSeconds),
            destinationNote: destinationNote
        )

        if isSharingLiveWalk, let code = shareCode {
            Task {
                try? await SupabaseService.shared.updateWalkEndTime(shareCode: code, targetEndTime: newEnd)
            }
        }
    }

    /// Broadcasts the user's live GPS location during an active walk, throttled to every 10 seconds or 20 meters.
    func updateLiveLocationIfNeeded(_ location: CLLocation) {
        guard isActive, isSharingLiveWalk, let code = shareCode else { return }

        let now = Date()
        if let lastDate = lastBroadcastDate,
           let lastLoc = lastBroadcastLocation {
            let elapsed = now.timeIntervalSince(lastDate)
            let moved = location.distance(from: lastLoc)
            guard elapsed >= 10 || moved >= 20 else { return }
        }

        lastBroadcastLocation = location
        lastBroadcastDate = now

        let coordinate = location.coordinate
        Task {
            try? await SupabaseService.shared.updateWalkLocation(shareCode: code, coordinate: coordinate)
        }
    }

    /// Builds a shareable "Walk With Me" message containing the live share code, destination, ETA, and current GPS link.
    func shareMessage(userLocation: CLLocation?) -> String {
        let name = userDisplayName.isEmpty ? "I" : userDisplayName
        var parts: [String] = []

        if name == "I" {
            parts.append("Walk With Me on Havn: I'm walking now.")
        } else {
            parts.append("Walk With Me on Havn: \(name) is walking now.")
        }

        if !destinationNote.isEmpty {
            parts.append("Heading to: \(destinationNote).")
        }

        if let endTime {
            let formatter = DateFormatter()
            formatter.timeStyle = .short
            parts.append("Expected check-in by \(formatter.string(from: endTime)).")
        }

        if let code = shareCode {
            parts.append("Live Guardian Code in Havn: \(code) (havn://walk/\(code)).")
        }

        if let loc = userLocation ?? lastBroadcastLocation {
            let lat = String(format: "%.5f", loc.coordinate.latitude)
            let lon = String(format: "%.5f", loc.coordinate.longitude)
            parts.append("Current location: https://maps.apple.com/?ll=\(lat),\(lon)")
        }

        return parts.joined(separator: " ")
    }

    /// Opens the SMS composer pre-addressed to the user's trusted contact(s) with the live "Walk With Me" invitation.
    func shareWalkViaSMS(userLocation: CLLocation?) {
        let contacts = MyPlacesStore.shared.contacts
        var phones = contacts.map {
            $0.phone.components(separatedBy: CharacterSet(charactersIn: "+0123456789").inverted).joined()
        }.filter { !$0.isEmpty }

        if phones.isEmpty {
            let fallback = UserDefaults.standard.string(forKey: "emergencyContactPhone") ?? ""
            let cleaned = fallback.components(separatedBy: CharacterSet(charactersIn: "+0123456789").inverted).joined()
            if !cleaned.isEmpty {
                phones = [cleaned]
            }
        }

        let bodyText = shareMessage(userLocation: userLocation)
        let encodedBody = bodyText.addingPercentEncoding(withAllowedCharacters: .urlQueryAllowed) ?? ""
        let recipientList = phones.joined(separator: ",")
        let urlString = recipientList.isEmpty ? "sms:&body=\(encodedBody)" : "sms:\(recipientList)&body=\(encodedBody)"

        if let url = URL(string: urlString) {
            UIApplication.shared.open(url)
        }
    }

    /// Disarms the safety timer using Face ID / Touch ID or device passcode fallback.
    func disarmWithBiometrics(completion: @escaping (Bool) -> Void = { _ in }) {
        let context = LAContext()
        var error: NSError?
        let reason = "Confirm you have arrived safely to disarm the Safety Timer."

        if context.canEvaluatePolicy(.deviceOwnerAuthentication, error: &error) {
            context.evaluatePolicy(.deviceOwnerAuthentication, localizedReason: reason) { [weak self] success, evalError in
                Task { @MainActor [weak self] in
                    guard let self else { return }
                    if success {
                        self.forceDisarm()
                        completion(true)
                    } else {
                        self.authErrorMessage = evalError?.localizedDescription ?? "Authentication failed."
                        completion(false)
                    }
                }
            }
        } else {
            // Simulator or device without passcode configured: allow direct disarm
            forceDisarm()
            completion(true)
        }
    }

    func forceDisarm() {
        let activeCode = shareCode
        let wasSharing = isSharingLiveWalk

        timer?.invalidate()
        timer = nil
        stopAudibleAlarm()
        state = .idle
        remainingSeconds = 0
        totalDurationSeconds = 0
        endTime = nil
        authErrorMessage = nil
        shareCode = nil
        isSharingLiveWalk = false
        lastBroadcastLocation = nil
        lastBroadcastDate = nil

        UserDefaults.standard.removeObject(forKey: endTimeKey)
        UserDefaults.standard.removeObject(forKey: totalDurationKey)
        UserDefaults.standard.removeObject(forKey: destinationKey)
        UserDefaults.standard.removeObject(forKey: shareCodeKey)
        UserDefaults.standard.removeObject(forKey: isSharingLiveKey)

        NotificationService.shared.cancelSafetyTimerNotifications()

        if wasSharing, let activeCode {
            Task {
                try? await SupabaseService.shared.completeWalk(shareCode: activeCode, status: "completed")
            }
        }
    }

    func triggerEscalationNow() {
        timer?.invalidate()
        timer = nil
        remainingSeconds = 0
        state = .escalated
        startAudibleAlarm()

        if isSharingLiveWalk, let activeCode = shareCode {
            Task {
                try? await SupabaseService.shared.completeWalk(shareCode: activeCode, status: "alarm_escalated")
            }
        }
    }

    /// Constructs and opens an SMS URL to the user's emergency contact with current coordinates.
    func sendEmergencySMS(userLocation: CLLocation?) {
        let primaryContact = MyPlacesStore.shared.contacts.first
        let phone = primaryContact?.phone ?? UserDefaults.standard.string(forKey: "emergencyContactPhone") ?? ""
        let contactName = primaryContact?.name ?? UserDefaults.standard.string(forKey: "emergencyContactName") ?? "Trusted Contact"
        let cleanedPhone = phone.components(separatedBy: CharacterSet(charactersIn: "+0123456789").inverted).joined()

        var message = "SOS Safety Alert from Havn: My safety walk timer expired without check-in."
        if !destinationNote.isEmpty {
            message += " Heading to: \(destinationNote)."
        }
        if let code = shareCode {
            message += " Live Guardian Code: \(code)."
        }
        if let loc = userLocation ?? lastBroadcastLocation {
            let lat = String(format: "%.5f", loc.coordinate.latitude)
            let lon = String(format: "%.5f", loc.coordinate.longitude)
            message += " Last known GPS location: https://maps.apple.com/?ll=\(lat),\(lon)"
        } else {
            message += " Please call or check on me (\(contactName))."
        }

        let encodedBody = message.addingPercentEncoding(withAllowedCharacters: .urlQueryAllowed) ?? ""
        let urlString = cleanedPhone.isEmpty ? "sms:&body=\(encodedBody)" : "sms:\(cleanedPhone)&body=\(encodedBody)"

        if let url = URL(string: urlString) {
            UIApplication.shared.open(url)
        }
    }

    // MARK: - Private Helpers

    private func restorePersistedTimerIfNeeded() {
        let savedTimestamp = UserDefaults.standard.double(forKey: endTimeKey)
        userDisplayName = UserDefaults.standard.string(forKey: userDisplayNameKey) ?? ""
        guard savedTimestamp > 0 else { return }

        let targetDate = Date(timeIntervalSince1970: savedTimestamp)
        let savedTotal = UserDefaults.standard.integer(forKey: totalDurationKey)
        let savedDest = UserDefaults.standard.string(forKey: destinationKey) ?? ""
        let savedCode = UserDefaults.standard.string(forKey: shareCodeKey)
        let savedSharing = UserDefaults.standard.bool(forKey: isSharingLiveKey)

        endTime = targetDate
        totalDurationSeconds = max(60, savedTotal)
        destinationNote = savedDest
        shareCode = savedCode
        isSharingLiveWalk = savedSharing

        let diff = Int(targetDate.timeIntervalSinceNow)
        if diff > 0 {
            remainingSeconds = diff
            state = diff <= 120 ? .expiringSoon : .running
            startTicking()
        } else {
            remainingSeconds = 0
            state = .escalated
            startAudibleAlarm()
        }
    }

    private func startTicking() {
        timer?.invalidate()
        timer = Timer.scheduledTimer(withTimeInterval: 1.0, repeats: true) { [weak self] _ in
            Task { @MainActor [weak self] in
                self?.tick()
            }
        }
    }

    private func tick() {
        guard let endTime else {
            forceDisarm()
            return
        }

        let remaining = Int(ceil(endTime.timeIntervalSinceNow))
        if remaining > 0 {
            remainingSeconds = remaining
            state = remaining <= 120 ? .expiringSoon : .running
        } else {
            triggerEscalationNow()
        }
    }

    private func startAudibleAlarm() {
        stopAudibleAlarm()
        AudioServicesPlayAlertSound(SystemSoundID(1005))
        alarmTimer = Timer.scheduledTimer(withTimeInterval: 3.0, repeats: true) { _ in
            AudioServicesPlayAlertSound(SystemSoundID(1005))
        }
    }

    func stopAudibleAlarm() {
        alarmTimer?.invalidate()
        alarmTimer = nil
    }
}
