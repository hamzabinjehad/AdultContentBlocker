import Foundation
import SafariServices

/// Unlure in Safari asks the Unlure app here (`browser.runtime.sendNativeMessage`). The answers
/// come from the app group the app already writes (`UnlureSafariLink`): Focus, the lock, the
/// person's reason and start day. Safari tells the app when it last checked in, its site access
/// and a count of walk-aways per day; never a host, an address or a page's text.
final class SafariWebExtensionHandler: NSObject, NSExtensionRequestHandling {
    func beginRequest(with context: NSExtensionContext) {
        let item = context.inputItems.first as? NSExtensionItem
        let message = item?.userInfo?[SFExtensionMessageKey] as? [String: Any] ?? [:]
        var reply: [String: Any] = ["ok": false, "reason": "no-app"]
        if let group = UserDefaults(suiteName: Edition.appGroup) {
            reply = UnlureSafariLink.answer(message, defaults: group) ?? ["ok": false, "reason": "unknown-op"]
        }
        let response = NSExtensionItem()
        response.userInfo = [SFExtensionMessageKey: reply]
        context.completeRequest(returningItems: [response], completionHandler: nil)
    }
}
