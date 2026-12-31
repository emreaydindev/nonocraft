import AuthenticationServices
import CryptoKit
import Shared
import SwiftUI

typealias AuthModel = ObservedViewModel<AuthViewModel, AuthUiState>

/// Sign in with Apple and Google (D§12): both count as a verified e-mail. App Store guideline 4.8
/// wants Apple wherever Google is offered. The shared `AuthViewModel` sends the token to the API
/// (with the guest's refresh token, so a guest is upgraded or merged); `RootView` owns it and moves
/// on when `isSuccess` turns true.
struct SocialSignInButtons: View {
    let googleLabel: String

    @EnvironmentObject private var auth: AuthModel
    @Environment(\.authorizationController) private var authorization
    @State private var provider: Provider?
    @State private var showGoogleUnavailable = false
    @State private var google = GoogleOAuth()

    private enum Provider { case apple, google }

    var body: some View {
        VStack(spacing: 12) {
            AppleSignInButton(action: startApple)
                .disabled(auth.state.isLoading)

            GoogleSignInButton(label: googleLabel, isLoading: auth.state.isLoading && provider == .google) {
                provider = .google
                startGoogle()
            }

            if let error = auth.state.error {
                Text(message(for: error))
                    .font(.app(13))
                    .foregroundColor(.dangerRed)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .accessibilityAddTraits(.updatesFrequently)
            }
        }
        // An error from another auth screen (they share the ViewModel) doesn't follow the user here.
        .onAppear(perform: clearError)
        .alert(L10n.string("auth_google_title"), isPresented: $showGoogleUnavailable) {
            Button(L10n.string("common_ok"), role: .cancel) {}
        } message: {
            Text(L10n.string("auth_google_unavailable"))
        }
    }

    private func clearError() {
        if auth.state.error != nil, !auth.state.isLoading {
            auth.viewModel.changeLoadingState(loading: false, error: nil)
        }
    }

    /// The server sends one code for any rejected social token; name the provider the user picked.
    private func message(for error: ErrorCode) -> String {
        if error == .googleSignInFailed, provider == .apple { return L10n.string("auth_apple_failed") }
        return error.message(.login)
    }

    private func startApple() {
        clearError()
        provider = .apple
        let request = ASAuthorizationAppleIDProvider().createRequest()
        request.requestedScopes = [.fullName, .email]
        Task {
            do {
                handleApple(.success(try await authorization.performRequest(request)))
            } catch {
                handleApple(.failure(error))
            }
        }
    }

    private func handleApple(_ result: Result<ASAuthorizationResult, Error>) {
        switch result {
        case .success(let authorization):
            guard case .appleID(let credential) = authorization,
                  let data = credential.identityToken,
                  let token = String(data: data, encoding: .utf8)
            else {
                auth.viewModel.showError(code: .googleSignInFailed)
                return
            }
            // Apple sends the name only the first time; the server keeps it as the username seed.
            let name = credential.fullName.map { PersonNameComponentsFormatter().string(from: $0) } ?? ""
            auth.viewModel.appleLogin(identityToken: token, fullName: name.isEmpty ? nil : name)
        case .failure(let error):
            if (error as? ASAuthorizationError)?.code == .canceled { return }
            auth.viewModel.showError(code: .googleSignInFailed)
        }
    }

    private func startGoogle() {
        clearError()
        guard google.isConfigured else {
            showGoogleUnavailable = true
            return
        }
        auth.viewModel.changeLoadingState(loading: true, error: nil)
        Task {
            do {
                let idToken = try await google.signIn()
                auth.viewModel.googleLogin(idToken: idToken)
            } catch GoogleOAuth.Failure.cancelled {
                auth.viewModel.changeLoadingState(loading: false, error: nil)
            } catch {
                auth.viewModel.changeLoadingState(loading: false, error: .googleSignInFailed)
            }
        }
    }
}

/// Apple's own button follows the phone's language, not the one chosen in Settings, so this is a custom one with
/// the title, logo and colours Apple's design rules allow.
private struct AppleSignInButton: View {
    let action: () -> Void
    @Environment(\.isEnabled) private var isEnabled

    var body: some View {
        Button(action: action) {
            HStack(spacing: 6) {
                Image(systemName: "apple.logo")
                Text(L10n.string("auth_continue_with_apple"))
            }
            .font(.system(size: 19, weight: .medium))
            .foregroundStyle(.black)
            .frame(maxWidth: .infinity, minHeight: 50)
            .background(.white, in: Capsule())
            .contentShape(Capsule())
        }
        .buttonStyle(.plain)
        .opacity(isEnabled ? 1 : 0.5)
    }
}

/// Google sign-in without the Google SDK: the OAuth authorization-code flow with PKCE in an
/// `ASWebAuthenticationSession`, as Google documents for iOS clients, then the code is exchanged for
/// an ID token that `/auth/google` verifies. The iOS client id comes from `GOOGLE_IOS_CLIENT_ID`
/// (project.yml → Info.plist `GoogleIOSClientID`); without one the button explains it isn't set up.
@MainActor
final class GoogleOAuth: NSObject, ASWebAuthenticationPresentationContextProviding {
    enum Failure: Error { case cancelled, failed }

    private let clientId: String
    private var session: ASWebAuthenticationSession?

    override init() {
        clientId = (Bundle.main.object(forInfoDictionaryKey: "GoogleIOSClientID") as? String)?
            .trimmingCharacters(in: .whitespaces) ?? ""
        super.init()
    }

    var isConfigured: Bool { clientId.hasSuffix(".apps.googleusercontent.com") }

    /// `123-abc.apps.googleusercontent.com` → `com.googleusercontent.apps.123-abc`
    private var scheme: String {
        clientId.split(separator: ".").reversed().joined(separator: ".")
    }

    private var redirectURI: String { "\(scheme):/oauth2redirect" }

    func signIn() async throws -> String {
        let verifier = Self.randomURLSafe(64)
        let challenge = Data(SHA256.hash(data: Data(verifier.utf8))).base64URL
        let state = Self.randomURLSafe(24)

        var components = URLComponents(string: "https://accounts.google.com/o/oauth2/v2/auth")!
        components.queryItems = [
            .init(name: "client_id", value: clientId),
            .init(name: "redirect_uri", value: redirectURI),
            .init(name: "response_type", value: "code"),
            .init(name: "scope", value: "openid email profile"),
            .init(name: "code_challenge", value: challenge),
            .init(name: "code_challenge_method", value: "S256"),
            .init(name: "state", value: state),
            .init(name: "prompt", value: "select_account"),
        ]

        let callback: URL = try await withCheckedThrowingContinuation { continuation in
            let session = ASWebAuthenticationSession(url: components.url!, callbackURLScheme: scheme) { url, error in
                if let url { continuation.resume(returning: url) }
                else if (error as? ASWebAuthenticationSessionError)?.code == .canceledLogin {
                    continuation.resume(throwing: Failure.cancelled)
                } else {
                    continuation.resume(throwing: Failure.failed)
                }
            }
            session.presentationContextProvider = self
            self.session = session
            if !session.start() { continuation.resume(throwing: Failure.failed) }
        }
        session = nil

        let items = URLComponents(url: callback, resolvingAgainstBaseURL: false)?.queryItems ?? []
        guard items.first(where: { $0.name == "state" })?.value == state,
              let code = items.first(where: { $0.name == "code" })?.value
        else { throw Failure.failed }
        return try await exchange(code: code, verifier: verifier)
    }

    private func exchange(code: String, verifier: String) async throws -> String {
        var request = URLRequest(url: URL(string: "https://oauth2.googleapis.com/token")!)
        request.httpMethod = "POST"
        request.setValue("application/x-www-form-urlencoded", forHTTPHeaderField: "Content-Type")
        var form = URLComponents()
        form.queryItems = [
            .init(name: "client_id", value: clientId),
            .init(name: "code", value: code),
            .init(name: "code_verifier", value: verifier),
            .init(name: "grant_type", value: "authorization_code"),
            .init(name: "redirect_uri", value: redirectURI),
        ]
        request.httpBody = form.percentEncodedQuery?.data(using: .utf8)
        let (data, response) = try await URLSession.shared.data(for: request)
        guard (response as? HTTPURLResponse)?.statusCode == 200,
              let json = try JSONSerialization.jsonObject(with: data) as? [String: Any],
              let idToken = json["id_token"] as? String
        else { throw Failure.failed }
        return idToken
    }

    nonisolated func presentationAnchor(for session: ASWebAuthenticationSession) -> ASPresentationAnchor {
        MainActor.assumeIsolated {
            UIApplication.shared.connectedScenes
                .compactMap { $0 as? UIWindowScene }
                .flatMap(\.windows)
                .first(where: \.isKeyWindow) ?? ASPresentationAnchor()
        }
    }

    private static func randomURLSafe(_ bytes: Int) -> String {
        var buffer = [UInt8](repeating: 0, count: bytes)
        _ = SecRandomCopyBytes(kSecRandomDefault, bytes, &buffer)
        return Data(buffer).base64URL
    }
}

private extension Data {
    var base64URL: String {
        base64EncodedString()
            .replacingOccurrences(of: "+", with: "-")
            .replacingOccurrences(of: "/", with: "_")
            .replacingOccurrences(of: "=", with: "")
    }
}
