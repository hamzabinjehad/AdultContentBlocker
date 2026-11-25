import Foundation

// MARK: - How a Chromium browser on macOS finds a native messaging host
//
// Read from Chromium's own source on 2026-11-25 (main branch); every claim
// below is what that code does, not what its docs suggest.
//
//  1. ONE file decides, and it is the first one that EXISTS:
//     `LaunchContext::FindManifest` looks for `<host>.json` first in
//     `chrome::DIR_USER_NATIVE_MESSAGING` (only when user-level hosts are
//     allowed), then in `chrome::DIR_NATIVE_MESSAGING`. The test is
//     `base::PathExists` — nothing more.
//     https://chromium.googlesource.com/chromium/src/+/main/chrome/browser/extensions/api/messaging/launch_context_posix.cc
//
//  2. There is NO fallback once a file is chosen. `LaunchInBackground` loads
//     that one manifest, then fails the connection outright if its `name` is
//     wrong (NOT_FOUND), if `allowed_origins` does not match the extension
//     (FORBIDDEN), or if `path` is not absolute or does not exist
//     (NOT_FOUND). A stale user-level file therefore hides a correct
//     system-level one, and a stale system-level file is final when no
//     user-level file exists. Usability must be judged on the file the
//     browser actually picks, including `allowed_origins` — not on "some
//     manifest exists somewhere".
//     https://chromium.googlesource.com/chromium/src/+/main/chrome/browser/extensions/api/messaging/launch_context.cc
//
//  3. `NativeMessagingUserLevelHosts`: only a MANAGED (policy) value counts.
//     `ChromeMessagingDelegate::IsNativeMessagingHostAllowed` returns
//     ALLOW_SYSTEM_ONLY when the pref is managed and false; `MessageService`
//     passes `allow_user_level = (permission == ALLOW_ALL)`, which makes step
//     1 skip the user directory entirely. Then nothing a non-admin writes can
//     change which manifest is used — and nothing this app writes can either.
//     https://chromium.googlesource.com/chromium/src/+/main/chrome/browser/extensions/api/messaging/chrome_messaging_delegate.cc
//     https://chromium.googlesource.com/chromium/src/+/main/extensions/browser/api/messaging/message_service.cc
//
//  4. Where the two directories are (macOS):
//     * DIR_USER_NATIVE_MESSAGING = <user data dir>/NativeMessagingHosts, the
//       user data dir being ~/Library/Application Support/<CrProductDirName>.
//     * DIR_NATIVE_MESSAGING is hard-coded: `/Library/Google/Chrome/…` for
//       Google-branded builds, `/Library/Application Support/Chromium/…` for
//       EVERY other build. There is no per-product system directory upstream;
//       a fork gets one only by patching it.
//     https://chromium.googlesource.com/chromium/src/+/main/chrome/common/chrome_paths.cc
//     https://chromium.googlesource.com/chromium/src/+/main/chrome/common/chrome_paths_mac.mm
//
//  5. Forks that patch it (each verified against that fork's source):
//     * Brave (every channel) overrides BOTH directories to Chrome's:
//       ~/Library/Application Support/Google/Chrome/NativeMessagingHosts and
//       /Library/Google/Chrome/NativeMessagingHosts — never BraveSoftware/….
//       https://github.com/brave/brave-core/blob/master/app/brave_main_delegate.cc
//       (BraveMainDelegate::PreSandboxStartup)
//     * Helium adds Chrome's directories AFTER its own, in this order: user
//       net.imput.helium, user Google/Chrome, system Chromium, system
//       Google/Chrome. It never reads /Library/Application Support/
//       net.imput.helium. Confirmed in Helium 0.22.2.1's framework binary,
//       whose path provider holds exactly those two /Library strings.
//       https://github.com/imputnet/helium/blob/main/patches/helium/core/scan-chrome-native-messaging-hosts.patch
//     * Edge (every channel): system /Library/Microsoft/Edge/NativeMessagingHosts,
//       user ~/Library/Application Support/Microsoft Edge[ Beta| Dev| Canary].
//       https://learn.microsoft.com/en-us/microsoft-edge/extensions/developer-guide/native-messaging
//
// Consequences this file is built on:
//  * A manifest is usable only if it is the one the browser picks and it
//    names a live bridge AND admits every id in `HisnExtensionIDs`.
//  * Without the policy, the user-level file wins, so the app CAN repair any
//    stale or foreign system file without administrator rights by writing a
//    correct user-level one.
//  * With the policy, only an administrator can fix a stale system file; the
//    app reports that (SetupChecklist) with the exact command, and writes
//    nothing, because a user-level file would be ignored.
//  * The protection the old "delete the user copy" rule gave is kept where it
//    is real: when the system file the browser would read is correct, the
//    app removes its own user-level copy so the admin-owned one decides. The
//    app only ever writes its own embedded bridge path, and a user-level file
//    counts as usable only when it is exactly that manifest, so a planted
//    file pointing anywhere else is treated as broken and replaced.
//    (Without the policy a non-admin can always plant a user-level file; the
//    policy, from the hardening profile, is what closes that, and it is
//    untouched here.)

/// Registers `HisnBridge` as a native messaging host for every Chromium-family
/// browser with a configured native link, and judges whether each browser can
/// actually reach it.
///
/// Without a manifest the browser actually reads, the extension has no
/// channel to the app at all. `background.js` learns the lock state through
/// `chrome.runtime.sendNativeMessage("app.hisn.bridge", …)`, and sustained
/// silence during a lock fails closed; the browser guard closes a linked
/// browser whose extension never checks in. So a link that exists but admits
/// the wrong ids is as bad as no link.
///
/// `macos/install_native_host.sh` is the hardened route: run with `sudo`, it
/// writes the system-level files, which need an administrator to install and
/// to remove. Paired with the profile's `NativeMessagingUserLevelHosts=false`,
/// that is what stops the person under a lock from re-pointing the link.
///
///  * **The extension IDs are pinned**, not discovered — they go in
///    `allowed_origins` before any extension is loaded. See
///    `extension/keys/README.md`.
///  * **The bridge path is resolved at runtime** from `Bundle.main`, so moving
///    the app cannot leave a manifest pointing at nothing.
public enum NativeMessagingInstaller {

    /// Every extension id allowed to reach the bridge: Hisn's and Unrot's
    /// unpacked ids (pinned by their manifest keys) and any store ids, from
    /// Info.plist. Every manifest the browser reads must admit ALL of them,
    /// or that extension is cut off from the app in that browser.
    static var extensionIDs: [String] {
        Bundle.main.object(forInfoDictionaryKey: "HisnExtensionIDs") as? [String] ?? []
    }

    static var storeURLs: [URL] {
        ["HisnChromeStoreURL", "HisnEdgeStoreURL"].compactMap { key in
            guard let value = Bundle.main.object(forInfoDictionaryKey: key) as? String,
                  let url = URL(string: value), url.scheme == "https",
                  ["chromewebstore.google.com", "microsoftedge.microsoft.com"].contains(url.host)
            else { return nil }
            return url
        }
    }

    static let hostName = "app.hisn.bridge"

    /// Chrome's system host directory, which Chrome, its channels, Brave and
    /// Helium all read.
    static let chromeSystemDir = "/Library/Google/Chrome/NativeMessagingHosts"
    /// Upstream Chromium's system host directory for every non-Google build
    /// that does not patch it (Chromium itself, Helium).
    static let chromiumSystemDir = "/Library/Application Support/Chromium/NativeMessagingHosts"
    static let edgeSystemDir = "/Library/Microsoft/Edge/NativeMessagingHosts"

    /// One browser's native-messaging lookup, in the browser's own order.
    ///
    /// This list mirrors the profile's `NATIVE_LINKED_BROWSER_IDS` in
    /// `make_profile.py`. It configures the link an installed extension can
    /// use; it does not prove that a fork accepts managed policy.
    struct Browser {
        let name: String
        /// The first system directory the browser checks — what
        /// `install_native_host.sh` writes for it. Admin-writable only.
        let systemDir: String
        /// The browser's own data folder under `~/Library/Application Support`
        /// (its `Default/` profile and `Local State`): presence marker and
        /// profile root. Not always where it looks for hosts — see Brave.
        let userSupportDir: String
        /// The app's bundle identifier — what `BrowserGuard` sees running and
        /// what the bridge records when this browser's extension checks in.
        let bundleID: String
        /// User-level host directories, relative to `~/Library/Application
        /// Support`, in lookup order. The first is the one the app writes.
        let userHostDirs: [String]
        /// System-level host directories, absolute, in lookup order.
        let systemHostDirs: [String]
        /// Whether this lookup was confirmed from the browser's source or its
        /// vendor's documentation. An unconfirmed system directory is never
        /// trusted enough to delete a working user-level link in its favour.
        let lookupVerified: Bool

        init(name: String, systemDir: String, userSupportDir: String, bundleID: String,
             userHostDirs: [String]? = nil, fallbackSystemDirs: [String] = [],
             lookupVerified: Bool = true) {
            self.name = name
            self.systemDir = systemDir
            self.userSupportDir = userSupportDir
            self.bundleID = bundleID
            self.userHostDirs = userHostDirs ?? ["\(userSupportDir)/NativeMessagingHosts"]
            self.systemHostDirs = [systemDir] + fallbackSystemDirs
            self.lookupVerified = lookupVerified
        }

        /// Edge's macOS policy domain differs from its application bundle IDs;
        /// every Edge channel reads `com.microsoft.Edge` (Microsoft, "Configure
        /// Microsoft Edge for macOS"). Never guess policy delivery from a
        /// display name.
        var policyDomain: String { NativeMessagingInstaller.policyDomain(bundleID) }

        /// A fork that keeps upstream's user directory and was given a system
        /// directory named after its product folder. Only Chromium itself is
        /// known to read `/Library/Application Support/<product>` this way
        /// (because its product folder IS "Chromium"); the others using this
        /// are unverified and say so.
        static func fork(_ name: String, _ productDir: String, bundleID: String,
                         lookupVerified: Bool) -> Browser {
            Browser(
                name: name,
                systemDir: "/Library/Application Support/\(productDir)/NativeMessagingHosts",
                userSupportDir: productDir,
                bundleID: bundleID,
                lookupVerified: lookupVerified)
        }
    }

    static let edgeBundleIDs: Set<String> = [
        "com.microsoft.edgemac", "com.microsoft.edgemac.Beta",
        "com.microsoft.edgemac.Dev", "com.microsoft.edgemac.Canary",
    ]

    static func policyDomain(_ bundleID: String) -> String {
        edgeBundleIDs.contains(bundleID) ? "com.microsoft.Edge" : bundleID
    }

    /// Internal so tests can cross-check it against `install_native_host.sh`
    /// (`testSystemPathsMatchTheShellInstaller`). Sources for each lookup are
    /// in the comment at the top of this file.
    ///
    /// `installIfNeeded` writes only where the browser's data folder already
    /// exists, so listing a browser that is not installed is free.
    ///
    /// Vivaldi, Opera and Arc are closed-source or unpublished at the level
    /// of `chrome_paths`; their directories follow each product folder and
    /// could not be confirmed, so `lookupVerified` is false for them.
    static let browsers = [
        Browser(name: "Chrome",
               systemDir: chromeSystemDir,
               userSupportDir: "Google/Chrome",
               bundleID: "com.google.Chrome"),
        // Google-branded channels share the system host folder (chrome_paths.cc
        // has no channel branch) but not their user-data folders.
        Browser(name: "Chrome Beta",
               systemDir: chromeSystemDir,
               userSupportDir: "Google/Chrome Beta",
               bundleID: "com.google.Chrome.beta"),
        Browser(name: "Chrome Dev",
               systemDir: chromeSystemDir,
               userSupportDir: "Google/Chrome Dev",
               bundleID: "com.google.Chrome.dev"),
        Browser(name: "Chrome Canary",
               systemDir: chromeSystemDir,
               userSupportDir: "Google/Chrome Canary",
               bundleID: "com.google.Chrome.canary"),
        Browser(name: "Edge",
               systemDir: edgeSystemDir,
               userSupportDir: "Microsoft Edge",
               bundleID: "com.microsoft.edgemac"),
        // Microsoft's native-messaging guide: one system folder for every
        // channel, "Microsoft Edge {Channel}" for the user folder. Bundle ids
        // as the Homebrew casks microsoft-edge@beta/@dev/@canary record them.
        Browser(name: "Edge Beta",
               systemDir: edgeSystemDir,
               userSupportDir: "Microsoft Edge Beta",
               bundleID: "com.microsoft.edgemac.Beta"),
        Browser(name: "Edge Dev",
               systemDir: edgeSystemDir,
               userSupportDir: "Microsoft Edge Dev",
               bundleID: "com.microsoft.edgemac.Dev"),
        Browser(name: "Edge Canary",
               systemDir: edgeSystemDir,
               userSupportDir: "Microsoft Edge Canary",
               bundleID: "com.microsoft.edgemac.Canary"),
        // Brave keeps profiles in BraveSoftware/Brave-Browser but reads hosts
        // only from Chrome's two folders (brave_main_delegate.cc).
        Browser(name: "Brave",
               systemDir: chromeSystemDir,
               userSupportDir: "BraveSoftware/Brave-Browser",
               bundleID: "com.brave.Browser",
               userHostDirs: ["Google/Chrome/NativeMessagingHosts"]),
        Browser.fork("Vivaldi", "Vivaldi", bundleID: "com.vivaldi.Vivaldi",
                     lookupVerified: false),
        Browser.fork("Opera", "com.operasoftware.Opera", bundleID: "com.operasoftware.Opera",
                     lookupVerified: false),
        Browser.fork("Arc", "Arc/User Data", bundleID: "company.thebrowser.Browser",
                     lookupVerified: false),
        Browser.fork("Chromium", "Chromium", bundleID: "org.chromium.Chromium",
                     lookupVerified: true),
        // Helium: its own user folder, then Chrome's; upstream's unbranded
        // system folder, then Chrome's (scan-chrome-native-messaging-hosts.patch).
        Browser(name: "Helium",
               systemDir: chromiumSystemDir,
               userSupportDir: "net.imput.helium",
               bundleID: "net.imput.helium",
               userHostDirs: ["net.imput.helium/NativeMessagingHosts",
                              "Google/Chrome/NativeMessagingHosts"],
               fallbackSystemDirs: [chromeSystemDir]),
    ]

    // MARK: - Install / repair

    /// Make every installed browser's effective link correct, at launch.
    ///
    /// Unconditional on whether a user-level file already exists: if the app
    /// moved, or Info.plist gained an id, a file left in place is a silent
    /// failure. Rewriting only what differs costs nothing.
    public static func installIfNeeded() {
        guard bridgeExecutablePath() != nil else {
            NSLog("[Hisn] HisnBridge not found in this bundle — "
                + "native messaging cannot be registered")
            return
        }
        for browser in browsers {
            reconcile(browser)
        }
    }

    /// Bring one browser's effective link to a manifest that admits every
    /// extension id and runs this app's bridge. Never writes to /Library.
    /// Returns whether the browser has a usable link afterwards.
    ///
    ///  * User-level hosts switched off by policy: the browser ignores
    ///    anything the app could write, so write nothing and report.
    ///  * The system file the browser would read is correct (and that lookup
    ///    is verified): remove the app's user-level copy so the admin-owned
    ///    file decides, as `install_native_host.sh` intends.
    ///  * Otherwise: write the app's own manifest in the first user-level
    ///    directory, which the browser checks before anything else.
    @discardableResult
    static func reconcile(_ browser: Browser, appSupport: URL? = nil,
                          userLevelAllowed: Bool? = nil,
                          bridgePath: String? = bridgeExecutablePath()) -> Bool {
        guard let support = appSupport ?? applicationSupport() else { return false }
        let allowed = userLevelAllowed ?? userLevelHostsAllowed(for: browser)
        func usable() -> Bool {
            linkIsUsable(for: browser, appSupport: support,
                         userLevelAllowed: allowed, bridgePath: bridgePath)
        }
        guard allowed else {
            if !usable() {
                NSLog("[Hisn] %@ only reads the administrator's browser link, and it "
                    + "does not admit every Hisn extension — run install_native_host.sh "
                    + "as an administrator", browser.name)
            }
            return usable()
        }
        let fm = FileManager.default
        guard fm.fileExists(atPath: support.appendingPathComponent(browser.userSupportDir).path),
              let bridge = bridgePath, let primaryDir = browser.userHostDirs.first
        else { return usable() }
        let hostsDir = support.appendingPathComponent(primaryDir, isDirectory: true)
        let primary = hostsDir.appendingPathComponent("\(hostName).json")

        if browser.lookupVerified,
           let system = resolve(browser, appSupport: support, userLevelAllowed: false),
           systemManifestIsUsable(at: system.url) {
            do {
                try removeRedundantUserManifest(at: primary)
            } catch {
                NSLog("[Hisn] could not remove a user-level browser link for %@: %@",
                      browser.name, error.localizedDescription)
            }
            if usable() { return true }
            // A fallback user-level folder the browser checks before any
            // system one (Helium reads Chrome's) holds a file that is not
            // this app's; outrank it with the first folder below.
        }

        if !userManifestIsUsable(at: primary, bridgePath: bridge) {
            guard let json = try? JSONSerialization.data(
                withJSONObject: hostManifest(bridgePath: bridge),
                options: [.prettyPrinted, .sortedKeys])
            else { return false }
            do {
                try fm.createDirectory(at: hostsDir, withIntermediateDirectories: true)
                try json.write(to: primary, options: .atomic)
                NSLog("[Hisn] native messaging host registered for %@ (user scope)",
                      browser.name)
            } catch {
                NSLog("[Hisn] could not register native messaging host for %@: %@",
                      browser.name, error.localizedDescription)
            }
        }
        return usable()
    }

    /// Chrome checks user scope first. Remove the app-created copy once the
    /// admin-owned one is correct, so it cannot shadow that copy.
    static func removeRedundantUserManifest(at url: URL) throws {
        guard FileManager.default.fileExists(atPath: url.path) else { return }
        try FileManager.default.removeItem(at: url)
    }

    // MARK: - Manifest content

    static func hostManifest(bridgePath: String) -> [String: Any] {
        [
            "name": hostName,
            "description": "Hisn lock-state bridge",
            "path": bridgePath,
            "type": "stdio",
            "allowed_origins": expectedOrigins,
        ]
    }

    static var expectedOrigins: [String] {
        extensionIDs.map { "chrome-extension://\($0)/" }
    }

    // MARK: - Judging a link

    enum Scope: Equatable { case user, system }

    /// The one manifest file the browser will load, per Chromium's
    /// `FindManifest`: the first that exists, user directories first when
    /// user-level hosts are allowed. nil when the browser would find none.
    static func resolve(_ browser: Browser, appSupport: URL,
                        userLevelAllowed: Bool) -> (url: URL, scope: Scope)? {
        let fm = FileManager.default
        if userLevelAllowed {
            for dir in browser.userHostDirs {
                let url = appSupport.appendingPathComponent(dir, isDirectory: true)
                    .appendingPathComponent("\(hostName).json")
                if fm.fileExists(atPath: url.path) { return (url, .user) }
            }
        }
        for dir in browser.systemHostDirs {
            let url = URL(fileURLWithPath: dir, isDirectory: true)
                .appendingPathComponent("\(hostName).json")
            if fm.fileExists(atPath: url.path) { return (url, .system) }
        }
        return nil
    }

    /// Whether the manifest this browser will actually load lets every Hisn
    /// extension reach a live bridge.
    static func linkIsUsable(for browser: Browser, appSupport: URL? = nil,
                             userLevelAllowed: Bool? = nil,
                             bridgePath: String? = bridgeExecutablePath()) -> Bool {
        guard let support = appSupport ?? applicationSupport() else { return false }
        let allowed = userLevelAllowed ?? userLevelHostsAllowed(for: browser)
        guard let found = resolve(browser, appSupport: support, userLevelAllowed: allowed)
        else { return false }
        switch found.scope {
        case .system: return systemManifestIsUsable(at: found.url)
        case .user: return userManifestIsUsable(at: found.url, bridgePath: bridgePath)
        }
    }

    /// What setup should say about one browser's link.
    public enum LinkHealth: Equatable {
        case working
        /// User-level hosts are allowed, so writing a user-level manifest
        /// fixes it without an administrator (launch, or the guard, does).
        case appCanRepair
        /// The browser reads only system-level files and the one it reads is
        /// missing or stale: only an administrator can fix this.
        case needsAdministrator
    }

    static func linkHealth(for browser: Browser, appSupport: URL? = nil,
                           userLevelAllowed: Bool? = nil,
                           bridgePath: String? = bridgeExecutablePath()) -> LinkHealth {
        let allowed = userLevelAllowed ?? userLevelHostsAllowed(for: browser)
        if linkIsUsable(for: browser, appSupport: appSupport,
                        userLevelAllowed: allowed, bridgePath: bridgePath) { return .working }
        return allowed && bridgePath != nil ? .appCanRepair : .needsAdministrator
    }

    /// The command an administrator runs, in the Hisn folder, to rewrite every
    /// system-level link so it admits every extension id this app lists.
    public static var administratorFixCommand: String {
        (["sudo macos/install_native_host.sh"] + extensionIDs.map { "--extension-id \($0)" })
            .joined(separator: " ")
    }

    /// A system-level (admin-owned) manifest: Chromium will use it if it is
    /// well-formed, names this host, runs an executable at an absolute path,
    /// and lists every Hisn extension id. Extra ids are the administrator's
    /// choice (a store id, say) and are allowed. A file this app cannot read
    /// or parse is NOT usable: Chromium runs as the same user and cannot use
    /// it either, so deferring to it would only guarantee a dead link.
    static func systemManifestIsUsable(at url: URL) -> Bool {
        guard let object = manifestObject(at: url),
              object["name"] as? String == hostName,
              object["type"] as? String == "stdio",
              let bridge = object["path"] as? String, bridge.hasPrefix("/"),
              FileManager.default.isExecutableFile(atPath: bridge),
              let origins = object["allowed_origins"] as? [String]
        else { return false }
        return !extensionIDs.isEmpty && Set(expectedOrigins).isSubset(of: Set(origins))
    }

    /// A user-level manifest is anyone's file, so it is trusted only when it
    /// is exactly the one this app writes: this bundle's bridge, and exactly
    /// the Hisn extension ids. Anything else — another path, an extra origin,
    /// a missing id — is treated as broken and replaced.
    static func userManifestIsUsable(at url: URL, bridgePath: String?) -> Bool {
        guard let bridgePath,
              FileManager.default.isExecutableFile(atPath: bridgePath),
              let object = manifestObject(at: url),
              object["name"] as? String == hostName,
              object["type"] as? String == "stdio",
              object["path"] as? String == bridgePath,
              let origins = object["allowed_origins"] as? [String]
        else { return false }
        return !extensionIDs.isEmpty && Set(origins) == Set(expectedOrigins)
            && origins.count == expectedOrigins.count
    }

    private static func manifestObject(at url: URL) -> [String: Any]? {
        guard let data = FileManager.default.contents(atPath: url.path) else { return nil }
        return (try? JSONSerialization.jsonObject(with: data)) as? [String: Any]
    }

    /// True if any system-level file exists where this browser looks.
    static func hasSystemManifest(for browser: Browser) -> Bool {
        browser.systemHostDirs.contains {
            FileManager.default.fileExists(atPath: "\($0)/\(hostName).json")
        }
    }

    /// Whether the system-level file this browser would load (when no
    /// user-level one exists) is correct for every Hisn extension.
    static func hasUsableSystemManifest(for browser: Browser) -> Bool {
        let dir = effectiveSystemDir(for: browser)
        return systemManifestIsUsable(at: URL(fileURLWithPath: "\(dir)/\(hostName).json"))
    }

    /// The system directory whose file this browser would load: the first
    /// with a manifest, else the first it checks.
    static func effectiveSystemDir(for browser: Browser) -> String {
        browser.systemHostDirs.first {
            FileManager.default.fileExists(atPath: "\($0)/\(hostName).json")
        } ?? browser.systemDir
    }

    /// Only a managed `NativeMessagingUserLevelHosts = false` turns user-level
    /// hosts off (ChromeMessagingDelegate checks IsManagedPreference). A value
    /// the person set themselves is not policy and is ignored by Chromium.
    static func userLevelHostsAllowed(for browser: Browser) -> Bool {
        let key = "NativeMessagingUserLevelHosts" as CFString
        let domain = browser.policyDomain as CFString
        guard CFPreferencesAppValueIsForced(key, domain) else { return true }
        return (CFPreferencesCopyAppValue(key, domain) as? Bool) ?? true
    }

    // MARK: - Browser guard entry points

    static func linkIsUsable(bundleID: String) -> Bool {
        guard let browser = browsers.first(where: { $0.bundleID == bundleID }) else { return false }
        return linkIsUsable(for: browser)
    }

    /// Restore a usable link when the effective one is missing, stale or not
    /// this app's. Never writes to /Library. Returns true when a usable route
    /// exists afterwards — false when only an administrator can fix it.
    @discardableResult
    static func repairLinkIfNeeded(bundleID: String) -> Bool {
        guard let browser = browsers.first(where: { $0.bundleID == bundleID }) else { return false }
        if linkIsUsable(for: browser) { return true }
        let repaired = reconcile(browser)
        if repaired { NSLog("[Hisn] repaired the native messaging link for %@", browser.name) }
        return repaired
    }

    // MARK: - Locating things

    private static func applicationSupport() -> URL? {
        FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask).first
    }

    /// `HisnBridge` is embedded at build time into `Contents/MacOS/`, next to
    /// the app's own binary — see the "Embed Bridge" copy phase in
    /// `generate_xcodeproj.py`. Resolved from `Bundle.main` and
    /// existence-checked: a manifest pointing at a binary that is not there
    /// fails silently inside the browser.
    static func bridgeExecutablePath() -> String? {
        let path = Bundle.main.bundlePath + "/Contents/MacOS/HisnBridge"
        return FileManager.default.isExecutableFile(atPath: path) ? path : nil
    }
}
