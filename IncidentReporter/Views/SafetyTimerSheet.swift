import SwiftUI
import CoreLocation

/// Sheet for starting, monitoring, or disarming a Safety Walk countdown timer with live "Walk With Me" Guardian sharing.
struct SafetyTimerSheet: View {
    @Bindable var timerService: SafetyTimerService = SafetyTimerService.shared
    let userLocation: CLLocation?
    @Environment(\.dismiss) private var dismiss

    @AppStorage("walkWithMeDisplayName") private var walkerDisplayName: String = ""
    @AppStorage("walkWithMeLiveSharingEnabled") private var shareLiveWalk: Bool = true

    @State private var myPlaces = MyPlacesStore.shared
    @State private var draftContactName: String = ""
    @State private var draftContactPhone: String = ""
    @State private var selectedMinutes: Int = 20
    @State private var destinationInput: String = ""
    @State private var isPresentingGuardianTracker = false

    private let minutePresets = [10, 20, 30, 45]

    var body: some View {
        NavigationStack {
            Form {
                if timerService.isActive {
                    activeTimerSections
                } else {
                    setupTimerSections
                }
            }
            .navigationTitle("Walk With Me & Timer")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button("Done") {
                        dismiss()
                    }
                }
            }
            .sheet(isPresented: $isPresentingGuardianTracker) {
                GuardianTrackSheet()
            }
            .onAppear {
                if walkerDisplayName.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty,
                   AuthService.shared.isSignedIn {
                    walkerDisplayName = AuthService.shared.displayName
                }
            }
        }
        .presentationDetents([.medium, .large])
        .presentationDragIndicator(.visible)
    }

    // MARK: - Setup Sections (Idle)

    @ViewBuilder
    private var setupTimerSections: some View {
        Section(
            header: Text("Check-In Duration"),
            footer: Text("If you don't confirm you are safe before the timer expires, an audible alarm sounds and an SOS message with your GPS coordinates can be sent to your trusted contact.")
        ) {
            Picker("Duration", selection: $selectedMinutes) {
                ForEach(minutePresets, id: \.self) { mins in
                    Text("\(mins) min").tag(mins)
                }
            }
            .pickerStyle(.segmented)

            HStack(spacing: 10) {
                Image(systemName: "mappin.and.ellipse")
                    .foregroundStyle(HavnTheme.brand)
                    .frame(width: 24)
                TextField("Destination note (e.g. Home, Odenplan)", text: $destinationInput)
            }
        }

        Section(
            header: Text("Walk With Me • Live Guardian Sharing"),
            footer: Text("Generates a unique live tracking code and broadcasts your real-time GPS coordinates so trusted contacts can follow your walk.")
        ) {
            Toggle(isOn: $shareLiveWalk) {
                Label("Share Live Walk with Guardians", systemImage: "dot.radiowaves.left.and.right")
            }
            .tint(HavnTheme.brand)

            if shareLiveWalk {
                HStack(spacing: 10) {
                    Image(systemName: "person.text.rectangle")
                        .foregroundStyle(HavnTheme.brand)
                        .frame(width: 24)
                    TextField("Your name shown to Guardians", text: $walkerDisplayName)
                }
            }
        }

        Section(
            header: Text("Trusted Guardian Contact"),
            footer: Text("Managed in My Page. Used to pre-fill a Walk With Me invitation or emergency SOS message with your live coordinates.")
        ) {
            if !myPlaces.contacts.isEmpty {
                ForEach(myPlaces.contacts) { contact in
                    TrustedContactRow(
                        name: contact.name,
                        phone: contact.phone,
                        isPrimary: contact.id == myPlaces.contacts.first?.id
                    )
                }
            } else {
                EmergencyContactInputView(
                    contactName: $draftContactName,
                    contactPhone: $draftContactPhone
                )
            }
        }

        Section {
            Button {
                let trimmedPhone = draftContactPhone.trimmingCharacters(in: .whitespaces)
                if !trimmedPhone.isEmpty && myPlaces.contacts.isEmpty {
                    let trimmedName = draftContactName.trimmingCharacters(in: .whitespaces)
                    myPlaces.contacts = [TrustedContact(name: trimmedName, phone: trimmedPhone)]
                }
                timerService.startTimer(
                    minutes: selectedMinutes,
                    destination: destinationInput,
                    shareLiveWalk: shareLiveWalk,
                    displayName: walkerDisplayName,
                    initialLocation: userLocation
                )
                if !shareLiveWalk {
                    dismiss()
                }
            } label: {
                Label(
                    shareLiveWalk ? "Start \(selectedMinutes)-Min Live Walk" : "Start \(selectedMinutes)-Min Safety Timer",
                    systemImage: shareLiveWalk ? "dot.radiowaves.left.and.right" : "figure.walk.motion"
                )
            }
            .buttonStyle(.havnPrimary)
            .listRowInsets(EdgeInsets(top: 6, leading: 0, bottom: 6, trailing: 0))
            .listRowBackground(Color.clear)
        }

        Section {
            Button {
                isPresentingGuardianTracker = true
            } label: {
                Label("Follow a Friend's Live Walk", systemImage: "dot.radiowaves.left.and.right")
                    .foregroundStyle(HavnTheme.brand)
            }
        }
    }

    // MARK: - Active / Escalated Sections

    @ViewBuilder
    private var activeTimerSections: some View {
        Section {
            VStack(spacing: 14) {
                ZStack {
                    Circle()
                        .stroke(Color.secondary.opacity(0.18), lineWidth: 10)
                        .frame(width: 140, height: 140)

                    Circle()
                        .trim(from: 0, to: 1.0 - timerService.progress)
                        .stroke(
                            timerService.state == .escalated ? HavnTheme.danger : (timerService.state == .expiringSoon ? HavnTheme.warning : HavnTheme.brand),
                            style: StrokeStyle(lineWidth: 10, lineCap: .round)
                        )
                        .rotationEffect(.degrees(-90))
                        .frame(width: 140, height: 140)
                        .animation(.linear(duration: 0.4), value: timerService.progress)

                    VStack(spacing: 4) {
                        if timerService.state == .escalated {
                            Image(systemName: "bell.and.waves.left.and.right.fill")
                                .font(.title)
                                .foregroundStyle(HavnTheme.danger)
                            Text("EXPIRED")
                                .font(.caption.bold())
                                .foregroundStyle(HavnTheme.danger)
                        } else {
                            Text(timerService.formattedRemainingTime)
                                .font(.system(size: 30, weight: .bold, design: .rounded).monospacedDigit())
                            Text("Remaining")
                                .font(.caption)
                                .foregroundStyle(.secondary)
                        }
                    }
                }
                .padding(.top, 8)

                if !timerService.destinationNote.isEmpty {
                    Label("Destination: \(timerService.destinationNote)", systemImage: "flag.checkered")
                        .font(.subheadline.weight(.medium))
                        .foregroundStyle(.secondary)
                }

                if let authError = timerService.authErrorMessage {
                    Text(authError)
                        .font(.caption)
                        .foregroundStyle(HavnTheme.danger)
                        .multilineTextAlignment(.center)
                }
            }
            .frame(maxWidth: .infinity)
            .padding(.vertical, 6)
        }

        if timerService.isSharingLiveWalk, let code = timerService.shareCode {
            Section("Walk With Me • Guardian Sharing") {
                WalkShareCard(
                    shareCode: code,
                    shareMessage: timerService.shareMessage(userLocation: userLocation),
                    lastUpdatedDate: timerService.lastBroadcastDate,
                    onSendToGuardians: {
                        timerService.shareWalkViaSMS(userLocation: userLocation)
                    }
                )
            }
        }

        Section("Safety Actions") {
            Button {
                timerService.disarmWithBiometrics { success in
                    if success {
                        dismiss()
                    }
                }
            } label: {
                Label("I'm Safe — Disarm with Face ID", systemImage: "faceid")
                    .font(.headline)
                    .foregroundStyle(HavnTheme.safe)
            }

            if timerService.state != .escalated {
                Button {
                    timerService.addFiveMinutes()
                } label: {
                    Label("Add 5 Extra Minutes", systemImage: "plus.circle.fill")
                        .foregroundStyle(HavnTheme.brand)
                }
            }

            Button(role: .destructive) {
                timerService.sendEmergencySMS(userLocation: userLocation)
            } label: {
                let primaryName = myPlaces.contacts.first?.name ?? ""
                Label(
                    primaryName.isEmpty
                        ? "Send Emergency SOS SMS Now"
                        : "Send SOS SMS to \(primaryName)",
                    systemImage: "message.badge.waveform.fill"
                )
                .font(.subheadline.weight(.semibold))
            }
        }
    }
}

#Preview {
    SafetyTimerSheet(userLocation: CLLocation(latitude: 59.3326, longitude: 18.0649))
}
