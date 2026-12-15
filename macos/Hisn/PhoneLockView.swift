import SwiftUI

/// Settings → Lock your phone. A step-by-step guide that makes Unlure impossible to remove
/// from an Android phone, keeps an iPhone's Screen Time passcode away from its owner, and
/// gives either back only after the wait.
struct PhoneLockSection: View {
    @StateObject private var model: PhoneLockModel
    private let live: Bool
    @State private var requests: [String: String] = [:]
    @State private var iphoneName = ""
    @State private var showPasscode = false
    @State private var shownRecovery: String?

    /// `preview` is for picture tests: it shows a prepared state and never talks to a phone.
    init(preview: PhoneLockModel? = nil) {
        _model = StateObject(wrappedValue: preview ?? PhoneLockModel())
        live = preview == nil
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 22) {
            Text("Make Unlure impossible to delete on your phone. Your Mac keeps the only key, and gives it back only after the wait you choose.")
                .font(.system(size: 13)).foregroundStyle(HnPalette.muted)
                .fixedSize(horizontal: false, vertical: true)

            waitPicker
            androidGuide
            if !model.devices.isEmpty { lockedList }
            iphoneGuide
            macNote
        }
        .task { if live { await model.scan(); await model.refreshTime() } }
    }

    // MARK: Wait

    private var waitPicker: some View {
        HnGroup(title: "Wait before unlocking") {
            HnGroupRow {
                Picker("Wait", selection: $model.waitHours) {
                    Text("1 day").tag(24)
                    Text("3 days").tag(72)
                    Text("7 days").tag(168)
                }
                .pickerStyle(.segmented)
                .labelsHidden()
            }
            HnHairline(inset: 16)
            HnGroupRow {
                Text("Counted by internet time, so changing this Mac's clock does not shorten it. Set before you lock; it can't be changed later.")
                    .font(.system(size: 12)).foregroundStyle(HnPalette.muted)
                    .fixedSize(horizontal: false, vertical: true)
            }
        }
    }

    // MARK: Android

    private var androidGuide: some View {
        HnGroup(title: "Android phone") {
            step(1, "Get the phone ready",
                 "Back up the phone. Install Unlure and finish its setup. Then sign out of every account in Settings → Accounts (Google, Samsung and others), and on a Samsung delete Secure Folder. You sign back in when the lock is done.")
            HnHairline(inset: 16)
            step(2, "Turn on USB debugging",
                 "Settings → About phone → tap Build number 7 times. Then Settings → Developer options → USB debugging. Plug the phone into this Mac and tap Allow on the phone.")
            HnHairline(inset: 16)
            HnGroupRow { connectRow }
            if let facts = model.facts {
                HnHairline(inset: 16)
                HnGroupRow { checks(facts) }
            }
            if !model.log.isEmpty {
                HnHairline(inset: 16)
                HnGroupRow {
                    VStack(alignment: .leading, spacing: 4) {
                        ForEach(model.log, id: \.self) { Text($0).font(.system(size: 12)) }
                    }
                    .leadingRow()
                }
            }
            if let code = model.newRecovery, model.step == .debugOff || model.step == .done {
                HnHairline(inset: 16)
                HnGroupRow { recoveryCard(code) }
            }
            if model.step == .debugOff {
                HnHairline(inset: 16)
                step(5, "Seal it",
                     "Last step: the phone turns USB debugging off for good, so no computer can remove Unlure either. After this only your Mac's answer, the recovery code and its wait, or erasing the phone undoes the lock.")
                HnGroupRow {
                    Button("Turn off USB debugging and seal") { Task { await model.turnDebuggingOff() } }
                        .buttonStyle(.borderedProminent).disabled(model.busy)
                        .padding(.leading, 34).leadingRow()
                }
            }
            if model.step == .done {
                HnHairline(inset: 16)
                step(6, "Done",
                     "Unplug the phone and sign your accounts back in. Unlure can't be uninstalled, Safe Mode and reset from Settings are off, and the phone can't add new users or a Secure Folder.")
            }
        }
    }

    @ViewBuilder private var connectRow: some View {
        if model.adb == nil {
            VStack(alignment: .leading, spacing: 8) {
                Text("Your Mac needs Android's free USB tool (platform tools).").font(.system(size: 13, weight: .medium))
                HStack {
                    Button("Get it from Google") {
                        if let url = URL(string: "https://developer.android.com/tools/releases/platform-tools") { NSWorkspace.shared.open(url) }
                    }
                    Button("I installed it") { model.refreshAdb() }
                }
                Text("Unzip it into your Downloads folder. Unlure finds it there.").font(.system(size: 12)).foregroundStyle(HnPalette.muted)
            }
            .leadingRow()
        } else {
            VStack(alignment: .leading, spacing: 8) {
                HStack {
                    if model.phones.isEmpty {
                        Text("No phone found. Plug it in and tap Allow on the phone.").font(.system(size: 13))
                    } else {
                        Text("Phone").font(.system(size: 13))
                        Picker("Phone", selection: $model.selected) {
                            ForEach(model.phones) { phone in
                                Text(phone.state == "device" ? phone.model : "\(phone.model) — tap Allow on the phone")
                                    .tag(Optional(phone.serial))
                            }
                        }
                        .labelsHidden()
                        .fixedSize()
                    }
                    Spacer()
                    Button("Look again") { Task { await model.scan() } }.disabled(model.busy)
                }
                if model.selectedPhone?.state == "device" {
                    Button("3. Check the phone") { Task { await model.check() } }
                        .buttonStyle(.borderedProminent).disabled(model.busy)
                }
                if model.busy { ProgressView().controlSize(.small) }
            }
            .leadingRow()
        }
    }

    private func checks(_ facts: PhoneFacts) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            if facts.problems.isEmpty || facts.alreadyOwner {
                Label("The phone is ready.", systemImage: "checkmark.circle.fill").foregroundStyle(.green)
                Button("4. Lock this phone") { Task { await model.lock() } }
                    .buttonStyle(.borderedProminent).disabled(model.busy)
            } else {
                Text("Fix these on the phone, then check again:").font(.system(size: 13, weight: .medium))
                ForEach(facts.problems, id: \.self) { problem in
                    Label(problem, systemImage: "xmark.circle").font(.system(size: 12))
                        .fixedSize(horizontal: false, vertical: true)
                }
            }
        }
        .leadingRow()
    }

    /// The lost-Mac recovery code, with what it does and doesn't do.
    private func recoveryCard(_ code: String) -> some View {
        VStack(alignment: .leading, spacing: 6) {
            Text("Recovery code, if this Mac is ever lost").font(.system(size: 13, weight: .semibold))
            HStack(spacing: 12) {
                Text(code).font(.system(size: 22, weight: .bold, design: .monospaced)).textSelection(.enabled)
                Button("Copy") {
                    NSPasteboard.general.clearContents()
                    NSPasteboard.general.setString(code, forType: .string)
                }
            }
            Text("Write it down or give it to someone you trust. Typed on the phone, it starts the same wait; it never skips it.")
                .font(.system(size: 12)).foregroundStyle(HnPalette.muted)
                .fixedSize(horizontal: false, vertical: true)
        }
        .leadingRow()
    }

    // MARK: Locked devices and unlocking

    private var lockedList: some View {
        HnGroup(title: "Locked by this Mac") {
            ForEach(Array(model.devices.enumerated()), id: \.element.id) { index, device in
                if index > 0 { HnHairline(inset: 16) }
                HnGroupRow { lockedRow(device) }
            }
        }
    }

    private func lockedRow(_ device: LockedDevice) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack {
                UnrotObject("\u{1F4F5}", size: 14).accessibilityHidden(true)
                Text(device.kind == .android ? "\(device.name)" : "\(device.name) · Screen Time passcode")
                    .font(.system(size: 13, weight: .semibold))
                Spacer()
                Text(device.waitHours == 24 ? "1-day wait" : "\(device.waitHours / 24)-day wait").font(.system(size: 12)).foregroundStyle(HnPalette.muted)
            }
            if device.kind == .android {
                HStack {
                    TextField("Code shown on the phone", text: Binding(
                        get: { requests[device.id] ?? device.pendingRequest.map(PhoneLockMath.group) ?? "" },
                        set: { requests[device.id] = $0 }))
                        .textFieldStyle(.roundedBorder).frame(maxWidth: 200)
                        .font(.system(size: 14, design: .monospaced))
                    Button("Unlock") { Task { await model.ask(device, request: requests[device.id] ?? "") } }
                }
            } else if device.pendingRequest == nil {
                Button("Get the passcode back") { Task { await model.ask(device, request: "reveal") } }
            }
            status(device)
            if let code = model.recoveryCode(for: device) {
                if shownRecovery == device.id {
                    recoveryCard(code)
                } else {
                    Button("Show recovery code") { shownRecovery = device.id }
                        .buttonStyle(.link).font(.system(size: 12))
                }
            }
        }
        .leadingRow()
    }

    @ViewBuilder private func status(_ device: LockedDevice) -> some View {
        if device.pendingRequest != nil {
            if model.trustedNow == nil {
                Text("Connect to the internet to check the time.").font(.system(size: 12)).foregroundStyle(.orange)
            } else if let answer = model.answer(device) {
                VStack(alignment: .leading, spacing: 6) {
                    Text(device.kind == .android ? "Type this answer on the phone:" : "The Screen Time passcode:")
                        .font(.system(size: 12))
                    Text(answer).font(.system(size: 26, weight: .bold, design: .monospaced)).textSelection(.enabled)
                    Button("Forget this device") { model.forget(device) }
                }
            } else if let left = model.remaining(device) {
                HStack {
                    Text("Unlocks in \(Self.duration(left)). Closing Unlure does not stop the wait.")
                        .font(.system(size: 12)).foregroundStyle(HnPalette.muted)
                    Button("Check again") { Task { await model.refreshTime() } }
                }
            }
        }
    }

    static func duration(_ seconds: TimeInterval) -> String {
        let formatter = DateComponentsFormatter()
        formatter.allowedUnits = seconds >= 3600 ? [.day, .hour] : [.minute, .second]
        formatter.unitsStyle = .full
        return formatter.string(from: seconds) ?? ""
    }

    // MARK: iPhone

    private var iphoneGuide: some View {
        HnGroup(title: "iPhone or iPad") {
            step(1, "Turn on Screen Time limits",
                 "On the iPhone: Settings → Screen Time → turn it on as your own iPhone. Then Content & Privacy Restrictions → on. App Store purchases → Deleting Apps: Don't Allow. App Store, Media, Web & Games → Web Content → Limit Adult Websites.")
            HnHairline(inset: 16)
            step(2, "Set a passcode you won't know",
                 "Tap Make a passcode below. On the iPhone, choose Screen Time → Lock Screen Time Settings and type it. When the iPhone asks for an Apple Account to recover it, tap Cancel: that is what keeps you from resetting it.")
            HnGroupRow {
                VStack(alignment: .leading, spacing: 8) {
                    if let code = model.iphonePasscode {
                        Text(showPasscode ? code : "• • • •").font(.system(size: 34, weight: .bold, design: .monospaced))
                        HStack {
                            Button(showPasscode ? "Hide" : "Show once") { showPasscode.toggle() }
                            TextField("Name, e.g. My iPhone", text: $iphoneName).textFieldStyle(.roundedBorder).frame(maxWidth: 200)
                            Button("I typed it — seal it") {
                                model.sealIphonePasscode(name: iphoneName); showPasscode = false
                            }
                            .buttonStyle(.borderedProminent)
                        }
                        Text("After sealing, the Mac shows it again only after the wait.")
                            .font(.system(size: 12)).foregroundStyle(HnPalette.muted)
                    } else {
                        Button("Make a passcode") { model.makeIphonePasscode(); showPasscode = true }
                            .buttonStyle(.borderedProminent)
                    }
                }
                .padding(.leading, 34)
                .leadingRow()
            }
            HnHairline(inset: 16)
            step(3, "Result",
                 "No app on the iPhone can be deleted and Screen Time can't be turned off without the passcode. Erasing the whole iPhone is the only way around it.")
        }
    }

    private var macNote: some View {
        HnCard {
            Text("The key is kept in this Mac account's Keychain. Anyone who knows this account's password can read it, so let someone you trust set that password, or keep the Mac with them.")
                .font(.system(size: 12)).foregroundStyle(HnPalette.muted)
                .fixedSize(horizontal: false, vertical: true)
        }
    }

    private func step(_ number: Int, _ title: LocalizedStringKey, _ body: LocalizedStringKey) -> some View {
        HnGroupRow {
            HStack(alignment: .top, spacing: 12) {
                Text("\(number)").font(.system(size: 13, weight: .bold))
                    .frame(width: 22, height: 22)
                    .background(Circle().fill(HnPalette.accentSoft))
                VStack(alignment: .leading, spacing: 3) {
                    Text(title).font(.system(size: 13, weight: .semibold))
                    Text(body).font(.system(size: 12)).foregroundStyle(HnPalette.muted)
                        .fixedSize(horizontal: false, vertical: true)
                }
            }
            .leadingRow()
        }
    }
}

private extension View {
    /// Group rows centre their content; every row on this page starts at the left edge.
    func leadingRow() -> some View { frame(maxWidth: .infinity, alignment: .leading) }
}
