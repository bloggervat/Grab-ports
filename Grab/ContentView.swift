import SwiftUI
import WebKit
import UIKit

struct ContentView: View {
    @AppStorage("didShowCreatorWelcome") private var didShowCreatorWelcome = false
    @State private var showCreatorWelcome = false
    @State private var isLoading = true
    @State private var loadFailed = false
    @State private var reloadID = UUID()

    var body: some View {
        ZStack {
            Color.black.ignoresSafeArea()

            GrabWebView(
                isLoading: $isLoading,
                loadFailed: $loadFailed,
                reloadID: reloadID
            )
            .ignoresSafeArea(edges: .bottom)

            if isLoading {
                ProgressView()
                    .tint(.white)
                    .scaleEffect(1.15)
                    .padding(18)
                    .background(.ultraThinMaterial, in: RoundedRectangle(cornerRadius: 16))
            }

            if loadFailed {
                VStack(spacing: 14) {
                    Image(systemName: "wifi.exclamationmark")
                        .font(.system(size: 34))
                    Text("Не удалось загрузить Grab")
                        .font(.headline)
                    Text("Проверьте подключение к интернету и попробуйте ещё раз.")
                        .font(.subheadline)
                        .multilineTextAlignment(.center)
                        .foregroundStyle(.secondary)
                    Button("Повторить") {
                        loadFailed = false
                        isLoading = true
                        reloadID = UUID()
                    }
                    .buttonStyle(.borderedProminent)
                    .tint(.white)
                    .foregroundStyle(.black)
                }
                .padding(28)
                .frame(maxWidth: 320)
                .background(Color(uiColor: .secondarySystemBackground), in: RoundedRectangle(cornerRadius: 22))
            }

            if showCreatorWelcome {
                creatorWelcome
                    .transition(.opacity)
                    .zIndex(10)
            }
        }
        .background(Color.black)
        .onAppear {
            if !didShowCreatorWelcome {
                showCreatorWelcome = true
            }
        }
    }

    private var creatorWelcome: some View {
        ZStack {
            Color.black.opacity(0.68)
                .ignoresSafeArea()

            VStack(spacing: 18) {
                Image(systemName: "sparkles")
                    .font(.system(size: 30, weight: .semibold))
                    .foregroundStyle(Color(red: 0.72, green: 0.42, blue: 1.0))
                    .padding(.top, 6)

                Text("Небольшое сообщение")
                    .font(.title3.bold())
                    .foregroundStyle(.white)

                Text("Это приложение адаптировал bloggervat. Если ты хочешь следить за обновлением приложения или за моей жизнью, подпишись на мой тгк:)")
                    .font(.body)
                    .multilineTextAlignment(.center)
                    .foregroundStyle(.white.opacity(0.88))
                    .fixedSize(horizontal: false, vertical: true)

                Button {
                    didShowCreatorWelcome = true
                    showCreatorWelcome = false
                    if let url = URL(string: "https://t.me/bedrockarzrp") {
                        UIApplication.shared.open(url)
                    }
                } label: {
                    Text("Подписаться")
                        .font(.headline)
                        .foregroundStyle(.white)
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 14)
                        .background(
                            LinearGradient(
                                colors: [Color(red: 0.58, green: 0.31, blue: 1.0), Color(red: 0.30, green: 0.27, blue: 0.95)],
                                startPoint: .leading,
                                endPoint: .trailing
                            ),
                            in: RoundedRectangle(cornerRadius: 14)
                        )
                }

                Button {
                    didShowCreatorWelcome = true
                    showCreatorWelcome = false
                } label: {
                    Text("Та не, спасибо")
                        .font(.subheadline.weight(.medium))
                        .foregroundStyle(.white.opacity(0.72))
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 10)
                }
            }
            .padding(24)
            .frame(maxWidth: 340)
            .background(
                RoundedRectangle(cornerRadius: 24)
                    .fill(Color(red: 0.075, green: 0.065, blue: 0.13))
                    .overlay(
                        RoundedRectangle(cornerRadius: 24)
                            .stroke(Color.purple.opacity(0.48), lineWidth: 1)
                    )
            )
            .padding(.horizontal, 24)
        }
    }
}

private struct GrabWebView: UIViewRepresentable {
    @Binding var isLoading: Bool
    @Binding var loadFailed: Bool
    let reloadID: UUID

    func makeCoordinator() -> Coordinator {
        Coordinator(isLoading: $isLoading, loadFailed: $loadFailed)
    }

    func makeUIView(context: Context) -> WKWebView {
        let configuration = WKWebViewConfiguration()
        configuration.websiteDataStore = .default()
        configuration.allowsInlineMediaPlayback = true
        configuration.mediaTypesRequiringUserActionForPlayback = []

        let webView = WKWebView(frame: .zero, configuration: configuration)
        webView.navigationDelegate = context.coordinator
        webView.uiDelegate = context.coordinator
        webView.allowsBackForwardNavigationGestures = true
        webView.scrollView.contentInsetAdjustmentBehavior = .never
        webView.isOpaque = false
        webView.backgroundColor = .black
        webView.scrollView.backgroundColor = .black

        context.coordinator.lastReloadID = reloadID
        webView.load(URLRequest(url: URL(string: "https://grabdot.app/?app=1")!))
        return webView
    }

    func updateUIView(_ webView: WKWebView, context: Context) {
        guard context.coordinator.lastReloadID != reloadID else { return }
        context.coordinator.lastReloadID = reloadID
        webView.load(URLRequest(url: URL(string: "https://grabdot.app/?app=1")!))
    }

    final class Coordinator: NSObject, WKNavigationDelegate, WKUIDelegate {
        @Binding var isLoading: Bool
        @Binding var loadFailed: Bool
        var lastReloadID: UUID?

        init(isLoading: Binding<Bool>, loadFailed: Binding<Bool>) {
            _isLoading = isLoading
            _loadFailed = loadFailed
        }

        private func isGrabURL(_ url: URL) -> Bool {
            guard let host = url.host?.lowercased() else { return false }
            return host == "grabdot.app" || host.hasSuffix(".grabdot.app")
        }

        func webView(_ webView: WKWebView, didStartProvisionalNavigation navigation: WKNavigation!) {
            isLoading = true
            loadFailed = false
        }

        func webView(_ webView: WKWebView, didFinish navigation: WKNavigation!) {
            isLoading = false
            loadFailed = false
        }

        func webView(_ webView: WKWebView, didFail navigation: WKNavigation!, withError error: Error) {
            isLoading = false
            loadFailed = true
        }

        func webView(_ webView: WKWebView, didFailProvisionalNavigation navigation: WKNavigation!, withError error: Error) {
            isLoading = false
            loadFailed = true
        }

        func webView(_ webView: WKWebView, decidePolicyFor navigationAction: WKNavigationAction,
                     decisionHandler: @escaping (WKNavigationActionPolicy) -> Void) {
            guard let url = navigationAction.request.url else {
                decisionHandler(.cancel)
                return
            }

            if isGrabURL(url) {
                decisionHandler(.allow)
                return
            }

            if navigationAction.navigationType == .linkActivated {
                UIApplication.shared.open(url)
                decisionHandler(.cancel)
                return
            }

            decisionHandler(.allow)
        }

        func webView(_ webView: WKWebView, createWebViewWith configuration: WKWebViewConfiguration,
                     for navigationAction: WKNavigationAction, windowFeatures: WKWindowFeatures) -> WKWebView? {
            guard navigationAction.targetFrame == nil, let url = navigationAction.request.url else {
                return nil
            }

            if isGrabURL(url) {
                webView.load(URLRequest(url: url))
            } else {
                UIApplication.shared.open(url)
            }
            return nil
        }
    }
}
