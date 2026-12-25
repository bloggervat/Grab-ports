import SwiftUI
import WebKit
import UIKit
import MediaPlayer

struct ContentView: View {
    @AppStorage("didShowCreatorWelcome") private var didShowCreatorWelcome = false
    @State private var showCreatorWelcome = false
    @State private var isLoading = true
    @State private var loadFailed = false
    @State private var isMediaPlaying = false
    @State private var mediaTitle = "Grab"
    @State private var reloadID = UUID()
    @AppStorage("grabSnowEnabled") private var snowEnabled = true
    @AppStorage("grabDancerEnabled") private var dancerEnabled = true
    @State private var showSettings = false

    var body: some View {
        ZStack {
            Color.black.ignoresSafeArea()

            GrabWebView(
                isLoading: $isLoading,
                loadFailed: $loadFailed,
                isMediaPlaying: $isMediaPlaying,
                mediaTitle: $mediaTitle,
                reloadID: reloadID
            )
            .ignoresSafeArea(edges: .bottom)

            if snowEnabled {
                SnowfallView()
                    .ignoresSafeArea()
                    .allowsHitTesting(false)
                    .accessibilityHidden(true)
            }

            if isMediaPlaying && dancerEnabled {
                DancingBuddy()
                    .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .bottomTrailing)
                    .padding(.trailing, 18)
                    .padding(.bottom, 34)
                    .allowsHitTesting(false)
                    .transition(.scale.combined(with: .opacity))
                    .zIndex(5)
            }

            if isLoading {
                ProgressView()
                    .tint(.white)
                    .scaleEffect(1.15)
                    .padding(18)
                    .background(.ultraThinMaterial, in: RoundedRectangle(cornerRadius: 16))
            }

            if loadFailed {
                VStack(spacing: 14) {
                    Image(systemName: "wifi.exclamationmark").font(.system(size: 34))
                    Text("Не удалось загрузить Grab").font(.headline)
                    Text("Проверьте подключение к интернету и попробуйте ещё раз.")
                        .font(.subheadline).multilineTextAlignment(.center).foregroundStyle(.secondary)
                    Button("Повторить") {
                        loadFailed = false
                        isLoading = true
                        reloadID = UUID()
                    }
                    .buttonStyle(.borderedProminent).tint(.white).foregroundStyle(.black)
                }
                .padding(28).frame(maxWidth: 320)
                .background(Color(uiColor: .secondarySystemBackground), in: RoundedRectangle(cornerRadius: 22))
            }

            if showSettings {
                settingsOverlay
                    .transition(.opacity.combined(with: .scale(scale: 0.97)))
                    .zIndex(20)
            }

            VStack {
                HStack {
                    Spacer()
                    Button {
                        withAnimation(.spring(response: 0.32, dampingFraction: 0.84)) {
                            showSettings = true
                        }
                    } label: {
                        Image(systemName: "gearshape.fill")
                            .font(.system(size: 18, weight: .semibold))
                            .foregroundStyle(.white)
                            .frame(width: 46, height: 46)
                            .background(.ultraThinMaterial, in: Circle())
                            .overlay(Circle().stroke(.white.opacity(0.22), lineWidth: 1))
                            .shadow(color: .black.opacity(0.25), radius: 10, y: 4)
                    }
                    .accessibilityLabel("Настройки Grab")
                }
                Spacer()
            }
            .padding(.top, 12)
            .padding(.trailing, 14)
            .zIndex(8)

            if showCreatorWelcome {
                creatorWelcome.transition(.opacity).zIndex(30)
            }
        }
        .background(Color.black)
        .animation(.spring(response: 0.38, dampingFraction: 0.78), value: isMediaPlaying)
        .onAppear {
            if !didShowCreatorWelcome { showCreatorWelcome = true }
        }
        .onChange(of: isMediaPlaying) { playing in
            updateNowPlaying(playing: playing, title: mediaTitle)
        }
        .onChange(of: mediaTitle) { title in
            updateNowPlaying(playing: isMediaPlaying, title: title)
        }
    }

    private var settingsOverlay: some View {
        ZStack {
            Color.black.opacity(0.78)
                .ignoresSafeArea()
                .contentShape(Rectangle())
                .onTapGesture {
                    withAnimation(.spring(response: 0.32, dampingFraction: 0.84)) {
                        showSettings = false
                    }
                }

            VStack(spacing: 0) {
                HStack {
                    VStack(alignment: .leading, spacing: 4) {
                        Text("Настройки")
                            .font(.system(size: 27, weight: .bold, design: .rounded))
                            .foregroundStyle(.white)
                        Text("Настрой Grab под себя")
                            .font(.subheadline)
                            .foregroundStyle(.white.opacity(0.62))
                    }
                    Spacer()
                    Button {
                        withAnimation(.spring(response: 0.32, dampingFraction: 0.84)) {
                            showSettings = false
                        }
                    } label: {
                        Image(systemName: "xmark")
                            .font(.system(size: 14, weight: .bold))
                            .foregroundStyle(.white)
                            .frame(width: 36, height: 36)
                            .background(.white.opacity(0.12), in: Circle())
                    }
                }
                .padding(.bottom, 26)

                settingRow(
                    title: "Снегопад",
                    subtitle: "Падающие снежинки поверх сайта",
                    icon: "snowflake",
                    isOn: $snowEnabled
                )

                Rectangle().fill(.white.opacity(0.1)).frame(height: 1).padding(.vertical, 16)

                settingRow(
                    title: "Танцующий человечек",
                    subtitle: "Показывать анимацию во время музыки",
                    icon: "figure.dance",
                    isOn: $dancerEnabled
                )

                Spacer(minLength: 20)

                Text("GRAB • НАСТРОЙКИ")
                    .font(.system(size: 10, weight: .bold, design: .rounded))
                    .tracking(2)
                    .foregroundStyle(.white.opacity(0.35))
            }
            .padding(24)
            .frame(maxWidth: 430, maxHeight: 420)
            .background(
                RoundedRectangle(cornerRadius: 28)
                    .fill(Color(red: 0.075, green: 0.065, blue: 0.15))
                    .overlay(RoundedRectangle(cornerRadius: 28).stroke(.white.opacity(0.15), lineWidth: 1))
            )
            .shadow(color: .black.opacity(0.4), radius: 35, y: 15)
            .padding(.horizontal, 22)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .ignoresSafeArea()
    }

    private func settingRow(title: String, subtitle: String, icon: String, isOn: Binding<Bool>) -> some View {
        HStack(spacing: 14) {
            Image(systemName: icon)
                .font(.system(size: 19, weight: .semibold))
                .foregroundStyle(Color(red: 0.78, green: 0.57, blue: 1))
                .frame(width: 44, height: 44)
                .background(Color.purple.opacity(0.18), in: RoundedRectangle(cornerRadius: 14))
            VStack(alignment: .leading, spacing: 4) {
                Text(title).font(.system(size: 16, weight: .semibold)).foregroundStyle(.white)
                Text(subtitle).font(.system(size: 12)).foregroundStyle(.white.opacity(0.58))
            }
            Spacer(minLength: 8)
            Toggle(title, isOn: isOn).labelsHidden().tint(.purple)
        }
    }

    private func updateNowPlaying(playing: Bool, title: String) {
        let center = MPNowPlayingInfoCenter.default()
        var info: [String: Any] = [
            MPMediaItemPropertyTitle: title.isEmpty ? "Grab" : title,
            MPMediaItemPropertyArtist: "Grab",
            MPNowPlayingInfoPropertyPlaybackRate: playing ? 1.0 : 0.0
        ]
        if let icon = UIImage(named: "AppIcon") {
            info[MPMediaItemPropertyArtwork] = MPMediaItemArtwork(boundsSize: icon.size) { _ in icon }
        }
        center.nowPlayingInfo = info
        center.playbackState = playing ? .playing : .paused

        let commands = MPRemoteCommandCenter.shared()
        commands.playCommand.isEnabled = true
        commands.pauseCommand.isEnabled = true
        commands.togglePlayPauseCommand.isEnabled = true
        commands.nextTrackCommand.isEnabled = true
        commands.previousTrackCommand.isEnabled = true
    }

    private var creatorWelcome: some View {
        ZStack {
            Color.black.opacity(0.68).ignoresSafeArea()
            VStack(spacing: 18) {
                Image(systemName: "sparkles")
                    .font(.system(size: 30, weight: .semibold))
                    .foregroundStyle(Color(red: 0.72, green: 0.42, blue: 1.0)).padding(.top, 6)
                Text("Небольшое сообщение").font(.title3.bold()).foregroundStyle(.white)
                Text("Это приложение адаптировал bloggervat. Если ты хочешь следить за обновлением приложения или за моей жизнью, подпишись на мой тгк:)")
                    .font(.body).multilineTextAlignment(.center).foregroundStyle(.white.opacity(0.88))
                    .fixedSize(horizontal: false, vertical: true)
                Button {
                    didShowCreatorWelcome = true
                    showCreatorWelcome = false
                    if let url = URL(string: "https://t.me/bedrockarzrp") { UIApplication.shared.open(url) }
                } label: {
                    Text("Подписаться").font(.headline).foregroundStyle(.white)
                        .frame(maxWidth: .infinity).padding(.vertical, 14)
                        .background(LinearGradient(colors: [Color(red: 0.58, green: 0.31, blue: 1.0), Color(red: 0.30, green: 0.27, blue: 0.95)], startPoint: .leading, endPoint: .trailing), in: RoundedRectangle(cornerRadius: 14))
                }
                Button {
                    didShowCreatorWelcome = true
                    showCreatorWelcome = false
                } label: {
                    Text("Та не, спасибо").font(.subheadline.weight(.medium))
                        .foregroundStyle(.white.opacity(0.72)).frame(maxWidth: .infinity).padding(.vertical, 10)
                }
            }
            .padding(24).frame(maxWidth: 340)
            .background(RoundedRectangle(cornerRadius: 24).fill(Color(red: 0.075, green: 0.065, blue: 0.13))
                .overlay(RoundedRectangle(cornerRadius: 24).stroke(Color.purple.opacity(0.48), lineWidth: 1)))
            .padding(.horizontal, 24)
        }
    }
}

private struct DancingBuddy: View {
    @State private var dance = false
    var body: some View {
        VStack(spacing: 2) {
            Text("🕺")
                .font(.system(size: 48))
                .rotationEffect(.degrees(dance ? 16 : -16))
                .offset(y: dance ? -7 : 2)
            Text("NOW PLAYING")
                .font(.system(size: 8, weight: .black, design: .rounded))
                .tracking(1.2)
                .foregroundStyle(.white.opacity(0.9))
        }
        .padding(9)
        .background(.ultraThinMaterial, in: RoundedRectangle(cornerRadius: 18))
        .overlay(RoundedRectangle(cornerRadius: 18).stroke(.white.opacity(0.18), lineWidth: 1))
        .onAppear {
            withAnimation(.easeInOut(duration: 0.32).repeatForever(autoreverses: true)) { dance = true }
        }
    }
}

private struct SnowfallView: View {
    private let flakes: [SnowFlake] = (0..<42).map { index in
        SnowFlake(
            x: CGFloat((index * 37 + 13) % 100) / 100,
            y: CGFloat((index * 61 + 7) % 100) / 100,
            size: CGFloat((index % 4) + 2),
            speed: Double((index % 5) + 3),
            drift: CGFloat((index % 7) - 3) * 2
        )
    }

    var body: some View {
        TimelineView(.animation(minimumInterval: 1.0 / 30.0, paused: false)) { timeline in
            let time = timeline.date.timeIntervalSinceReferenceDate
            GeometryReader { proxy in
                Canvas { context, size in
                    for flake in flakes {
                        let progress = (time / flake.speed + Double(flake.y)).truncatingRemainder(dividingBy: 1)
                        let x = (flake.x * size.width + flake.drift * CGFloat(sin(time * 0.7 + Double(flake.x) * 8)))
                            .truncatingRemainder(dividingBy: size.width)
                        let y = CGFloat(progress) * size.height
                        let rect = CGRect(x: x, y: y, width: flake.size, height: flake.size)
                        context.fill(Path(ellipseIn: rect), with: .color(.white.opacity(0.55)))
                    }
                }
                .frame(width: proxy.size.width, height: proxy.size.height)
            }
        }
    }
}

private struct SnowFlake {
    let x: CGFloat
    let y: CGFloat
    let size: CGFloat
    let speed: Double
    let drift: CGFloat
}

private struct GrabWebView: UIViewRepresentable {
    @Binding var isLoading: Bool
    @Binding var loadFailed: Bool
    @Binding var isMediaPlaying: Bool
    @Binding var mediaTitle: String
    let reloadID: UUID

    func makeCoordinator() -> Coordinator {
        Coordinator(isLoading: $isLoading, loadFailed: $loadFailed, isMediaPlaying: $isMediaPlaying, mediaTitle: $mediaTitle)
    }

    func makeUIView(context: Context) -> WKWebView {
        let configuration = WKWebViewConfiguration()
        configuration.websiteDataStore = .default()
        configuration.allowsInlineMediaPlayback = true
        configuration.mediaTypesRequiringUserActionForPlayback = []
        let controller = WKUserContentController()
        controller.add(context.coordinator, name: "grabMedia")
        let observer = """
        (() => {
          const report = () => {
            const media = [...document.querySelectorAll('audio,video')];
            const active = media.find(el => !el.paused && !el.ended);
            const title = document.title || 'Grab';
            window.webkit.messageHandlers.grabMedia.postMessage({ playing: !!active, title });
          };
          document.addEventListener('play', report, true);
          document.addEventListener('pause', report, true);
          document.addEventListener('ended', report, true);
          new MutationObserver(report).observe(document.documentElement, { childList: true, subtree: true });
          setInterval(report, 1200);
          report();
        })();
        """
        controller.addUserScript(WKUserScript(source: observer, injectionTime: .atDocumentEnd, forMainFrameOnly: true))
        configuration.userContentController = controller

        let webView = WKWebView(frame: .zero, configuration: configuration)
        webView.navigationDelegate = context.coordinator
        webView.uiDelegate = context.coordinator
        webView.allowsBackForwardNavigationGestures = true
        webView.scrollView.contentInsetAdjustmentBehavior = .never
        webView.isOpaque = false
        webView.backgroundColor = .black
        webView.scrollView.backgroundColor = .black
        context.coordinator.webView = webView
        context.coordinator.lastReloadID = reloadID
        context.coordinator.installRemoteCommands()
        webView.load(URLRequest(url: URL(string: "https://grabdot.app/?app=1")!))
        return webView
    }

    func updateUIView(_ webView: WKWebView, context: Context) {
        guard context.coordinator.lastReloadID != reloadID else { return }
        context.coordinator.lastReloadID = reloadID
        webView.load(URLRequest(url: URL(string: "https://grabdot.app/?app=1")!))
    }

    final class Coordinator: NSObject, WKNavigationDelegate, WKUIDelegate, WKScriptMessageHandler {
        @Binding var isLoading: Bool
        @Binding var loadFailed: Bool
        @Binding var isMediaPlaying: Bool
        @Binding var mediaTitle: String
        weak var webView: WKWebView?
        var lastReloadID: UUID?

        init(isLoading: Binding<Bool>, loadFailed: Binding<Bool>, isMediaPlaying: Binding<Bool>, mediaTitle: Binding<String>) {
            _isLoading = isLoading
            _loadFailed = loadFailed
            _isMediaPlaying = isMediaPlaying
            _mediaTitle = mediaTitle
        }

        func installRemoteCommands() {
            let commands = MPRemoteCommandCenter.shared()
            commands.playCommand.addTarget { [weak self] _ in self?.runMediaCommand("play"); return .success }
            commands.pauseCommand.addTarget { [weak self] _ in self?.runMediaCommand("pause"); return .success }
            commands.togglePlayPauseCommand.addTarget { [weak self] _ in self?.runMediaCommand("toggle"); return .success }
            commands.nextTrackCommand.addTarget { [weak self] _ in self?.runMediaCommand("next"); return .success }
            commands.previousTrackCommand.addTarget { [weak self] _ in self?.runMediaCommand("previous"); return .success }
        }

        private func runMediaCommand(_ command: String) {
            let js = """
            (() => {
              const media = [...document.querySelectorAll('audio,video')];
              const el = media.find(x => !x.paused && !x.ended) || media[0];
              if ('\(command)' === 'play') { if (el) el.play(); return; }
              if ('\(command)' === 'pause') { if (el) el.pause(); return; }
              if ('\(command)' === 'toggle') { if (el) { el.paused ? el.play() : el.pause(); return; } }
              const words = '\(command)' === 'next' ? /next|следующ|впер[её]д/i : /previous|prev|предыдущ|назад/i;
              const button = [...document.querySelectorAll('button,[role=button]')].find(b => words.test((b.getAttribute('aria-label') || '') + ' ' + (b.getAttribute('title') || '') + ' ' + (b.innerText || '')));
              if (button) button.click();
            })();
            """
            DispatchQueue.main.async { self.webView?.evaluateJavaScript(js) }
        }

        func userContentController(_ userContentController: WKUserContentController, didReceive message: WKScriptMessage) {
            guard let data = message.body as? [String: Any] else { return }
            DispatchQueue.main.async {
                self.isMediaPlaying = data["playing"] as? Bool ?? false
                self.mediaTitle = data["title"] as? String ?? "Grab"
            }
        }

        private func isGrabURL(_ url: URL) -> Bool {
            guard let host = url.host?.lowercased() else { return false }
            return host == "grabdot.app" || host.hasSuffix(".grabdot.app")
        }

        func webView(_ webView: WKWebView, didStartProvisionalNavigation navigation: WKNavigation!) {
            isLoading = true; loadFailed = false
        }
        func webView(_ webView: WKWebView, didFinish navigation: WKNavigation!) {
            isLoading = false; loadFailed = false
        }
        func webView(_ webView: WKWebView, didFail navigation: WKNavigation!, withError error: Error) {
            isLoading = false; loadFailed = true
        }
        func webView(_ webView: WKWebView, didFailProvisionalNavigation navigation: WKNavigation!, withError error: Error) {
            isLoading = false; loadFailed = true
        }
        func webView(_ webView: WKWebView, decidePolicyFor navigationAction: WKNavigationAction, decisionHandler: @escaping (WKNavigationActionPolicy) -> Void) {
            guard let url = navigationAction.request.url else { decisionHandler(.cancel); return }
            if isGrabURL(url) { decisionHandler(.allow); return }
            if navigationAction.navigationType == .linkActivated {
                UIApplication.shared.open(url); decisionHandler(.cancel); return
            }
            decisionHandler(.allow)
        }
        func webView(_ webView: WKWebView, createWebViewWith configuration: WKWebViewConfiguration, for navigationAction: WKNavigationAction, windowFeatures: WKWindowFeatures) -> WKWebView? {
            guard navigationAction.targetFrame == nil, let url = navigationAction.request.url else { return nil }
            if isGrabURL(url) { webView.load(URLRequest(url: url)) } else { UIApplication.shared.open(url) }
            return nil
        }
    }
}
