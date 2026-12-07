import SwiftUI
import AuthenticationServices

/// Optional sign-in sheet supporting Sign in with Apple, Passwordless Email Code (OTP),
/// and Email + Password. Never blocks core safety features.
struct AuthSheet: View {
    enum EmailMode: String, CaseIterable, Identifiable {
        case otp = "Email Code"
        case password = "Password"

        var id: String { rawValue }
    }

    @Environment(\.dismiss) private var dismiss
    @Environment(\.colorScheme) private var colorScheme
    @State private var authService = AuthService.shared

    @State private var emailMode: EmailMode = .otp
    @State private var isCreatingAccount = false
    @State private var email = ""
    @State private var password = ""
    @State private var displayName = ""
    @State private var otpCode = ""
    @State private var didSendOTP = false
    @State private var currentAppleNonce: String?

    @State private var feedbackMessage: String?
    @State private var isError = false

    var body: some View {
        NavigationStack {
            Form {
                headerSection
                appleSignInSection
                emailAuthSection
                privacyFooterSection
            }
            .navigationTitle("Sign In to Havn")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") {
                        dismiss()
                    }
                }
            }
        }
        .presentationDragIndicator(.visible)
    }

    // MARK: - Sections

    private var headerSection: some View {
        Section {
            VStack(alignment: .leading, spacing: 8) {
                HStack(spacing: 10) {
                    Image(systemName: "shield.lefthalf.filled.badge.checkmark")
                        .font(.title2)
                        .foregroundStyle(.teal)
                    Text("Optional Account — Always Free Core Safety")
                        .font(.headline)
                }

                Text("Sign in to sync Trygghet Plus across devices, unlock a university or workplace license automatically, and earn a Verified Reporter badge.")
                    .font(.caption)
                    .foregroundStyle(.secondary)
            }
            .padding(.vertical, 4)
        }
    }

    private var appleSignInSection: some View {
        Section("Quick Sign In") {
            SignInWithAppleButton(.signIn) { request in
                let rawNonce = AuthService.randomNonceString()
                currentAppleNonce = rawNonce
                request.requestedScopes = [.fullName, .email]
                request.nonce = AuthService.sha256(rawNonce)
            } onCompletion: { result in
                handleAppleSignIn(result)
            }
            .signInWithAppleButtonStyle(colorScheme == .dark ? .white : .black)
            .frame(height: 46)
            .clipShape(RoundedRectangle(cornerRadius: 10, style: .continuous))
            .listRowInsets(EdgeInsets(top: 8, leading: 16, bottom: 8, trailing: 16))
        }
    }

    private var emailAuthSection: some View {
        Section(
            header: Text("Email (Personal, University or Work)"),
            footer: Text("Using a partner university or employer email (e.g. @student.uu.se or @ki.se) automatically unlocks your organization's license.")
        ) {
            Picker("Method", selection: $emailMode) {
                ForEach(EmailMode.allCases) { mode in
                    Text(LocalizedStringKey(mode.rawValue)).tag(mode)
                }
            }
            .pickerStyle(.segmented)

            TextField("Email address", text: $email)
                .textContentType(.emailAddress)
                .keyboardType(.emailAddress)
                .textInputAutocapitalization(.never)
                .autocorrectionDisabled()

            if emailMode == .otp {
                if didSendOTP {
                    TextField("6-digit verification code", text: $otpCode)
                        .keyboardType(.numberPad)
                        .textContentType(.oneTimeCode)

                    Button {
                        Task { await verifyOTP() }
                    } label: {
                        HStack {
                            Spacer()
                            if authService.isLoading {
                                ProgressView()
                            } else {
                                Text("Verify & Sign In")
                                    .fontWeight(.semibold)
                            }
                            Spacer()
                        }
                    }
                    .disabled(authService.isLoading || otpCode.trimmingCharacters(in: .whitespaces).isEmpty)

                    Button("Send a new code") {
                        Task { await sendOTP() }
                    }
                    .font(.caption)
                    .foregroundStyle(.teal)
                } else {
                    Button {
                        Task { await sendOTP() }
                    } label: {
                        HStack {
                            Spacer()
                            if authService.isLoading {
                                ProgressView()
                            } else {
                                Text("Send One-Time Code")
                                    .fontWeight(.semibold)
                            }
                            Spacer()
                        }
                    }
                    .disabled(authService.isLoading || email.trimmingCharacters(in: .whitespaces).isEmpty)
                }
            } else {
                if isCreatingAccount {
                    TextField("Display name (optional)", text: $displayName)
                        .textContentType(.name)
                }

                SecureField("Password (min 6 characters)", text: $password)
                    .textContentType(isCreatingAccount ? .newPassword : .password)

                Button {
                    Task { await submitEmailPassword() }
                } label: {
                    HStack {
                        Spacer()
                        if authService.isLoading {
                            ProgressView()
                        } else {
                            Text(isCreatingAccount ? "Create Account" : "Sign In")
                                .fontWeight(.semibold)
                        }
                        Spacer()
                    }
                }
                .disabled(authService.isLoading || email.isEmpty || password.count < 6)

                Button {
                    withAnimation {
                        isCreatingAccount.toggle()
                        feedbackMessage = nil
                    }
                } label: {
                    Text(isCreatingAccount ? "Already have an account? Sign In" : "New to Havn? Create an Account")
                        .font(.caption)
                        .foregroundStyle(.teal)
                }
            }

            if let feedbackMessage {
                Label(feedbackMessage, systemImage: isError ? "exclamationmark.triangle.fill" : "checkmark.circle.fill")
                    .font(.caption)
                    .foregroundStyle(isError ? .red : .green)
            }
        }
    }

    private var privacyFooterSection: some View {
        Section {
            Label(
                "Your Home address, saved places, and emergency contacts remain strictly on your device and are never uploaded.",
                systemImage: "lock.shield.fill"
            )
            .font(.caption)
            .foregroundStyle(.secondary)
        }
    }

    // MARK: - Actions

    private func handleAppleSignIn(_ result: Result<ASAuthorization, any Error>) {
        switch result {
        case .success(let authorization):
            guard let credential = authorization.credential as? ASAuthorizationAppleIDCredential,
                  let tokenData = credential.identityToken,
                  let idToken = String(data: tokenData, encoding: .utf8),
                  let rawNonce = currentAppleNonce else {
                isError = true
                feedbackMessage = AuthError.appleTokenMissing.localizedDescription
                return
            }

            var fullNameParts: [String] = []
            if let given = credential.fullName?.givenName, !given.isEmpty { fullNameParts.append(given) }
            if let family = credential.fullName?.familyName, !family.isEmpty { fullNameParts.append(family) }
            let composedName = fullNameParts.isEmpty ? nil : fullNameParts.joined(separator: " ")

            Task {
                do {
                    try await authService.signInWithApple(idToken: idToken, rawNonce: rawNonce, fullName: composedName)
                    dismiss()
                } catch {
                    isError = true
                    feedbackMessage = error.localizedDescription
                }
            }

        case .failure(let error):
            let nsError = error as NSError
            if nsError.code == ASAuthorizationError.canceled.rawValue {
                return
            }
            isError = true
            feedbackMessage = "Sign in with Apple unavailable on this build (\(error.localizedDescription)). You can use Email Sign-In below."
        }
    }

    private func sendOTP() async {
        feedbackMessage = nil
        do {
            try await authService.sendEmailOTP(email: email)
            withAnimation {
                didSendOTP = true
                isError = false
                feedbackMessage = "Verification code sent to \(email). Check your inbox."
            }
        } catch {
            isError = true
            feedbackMessage = error.localizedDescription
        }
    }

    private func verifyOTP() async {
        feedbackMessage = nil
        do {
            try await authService.verifyEmailOTP(email: email, code: otpCode)
            dismiss()
        } catch {
            isError = true
            feedbackMessage = error.localizedDescription
        }
    }

    private func submitEmailPassword() async {
        feedbackMessage = nil
        do {
            if isCreatingAccount {
                let needsEmailConfirmation = try await authService.signUpWithEmail(
                    email: email,
                    password: password,
                    displayName: displayName
                )
                if needsEmailConfirmation {
                    isError = false
                    feedbackMessage = "Account created! Please check your email to confirm your address, then sign in."
                    isCreatingAccount = false
                } else {
                    dismiss()
                }
            } else {
                try await authService.signInWithEmail(email: email, password: password)
                dismiss()
            }
        } catch {
            isError = true
            feedbackMessage = error.localizedDescription
        }
    }
}

#Preview {
    AuthSheet()
}
