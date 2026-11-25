# Mac browser guard: no browser without the extension

Date: 12 November 2026.

## What changed

The Mac guard no longer leaves a linked Chromium browser open indefinitely
when its extension stops checking in. A missing heartbeat that the guard can
read is now a visible recovery countdown:

| Browser | Missing connection | Countdown |
|---|---|---|
| Linked Chromium browser (`NativeMessagingInstaller.browsers`) | no process-scoped heartbeat, no profile evidence | 1 minute (`warnSilent`), floored at the launch/wake grace |
| Linked Chromium browser | standard profile confirms removal/disablement | 5 minutes (`warnProfileLoss`) |
| Unsupported browser (Safari, Firefox, Tor, an unknown fork) | no Hisn inside it | 1 minute (`warnUncovered`) |
| Linked browser, remembered locked-authority IPC outage | check-ins cannot be read at all | no countdown (`attention`); the browser is shown as waiting |

A heartbeat that returns inside the window cancels the close. A browser
relaunched without repair after a silence closure gets the full one-minute
warning again; a profile-confirmed loss keeps the full five minutes. The delayed
force-close recheck now accepts either still-confirmed profile loss or a
heartbeat that is still absent, and refuses to act when the check-in source is
unreadable.

Build 33 also rebuilds a missing or stale user-scope native-messaging link
while the guard runs, before deciding to close a browser whose extension has
not checked in. A working system link is still deferred to and `/Library` is
never written; without a rebuildable route the one-minute countdown still
applies.

## Why

The extension is the layer that reads page text and carries Hisn's rules inside
the browser. The 2026-11-09/10 pass made silence "attention" so a delayed
Chrome service-worker alarm would not close a working browser. That safety
turned into a hole: a browser whose standard profile could not be read, whose
native-host link was removed, or whose profile path is non-standard could run
without the extension forever. This change makes the absence of a readable
extension connection the enforcement signal and keeps the one-minute warning as
the recovery allowance.

## What was kept from the previous pass

- Process-scoped check-ins: a healthy sibling process or another browser cannot
  lend proof.
- Launch-date rejection: a stamp from a previous process with a reused PID does
  not verify a new instance.
- Profile evidence: two separated reads are still needed to claim confirmed
  removal/disablement, and those reads still extend the countdown to five
  minutes. Unreadable or conflicting preferences are not removal evidence.
- Authority handling: a live empty check-in record remains authoritative-empty;
  editable local defaults are still not trusted during a remembered locked
  outage.
- Wake/launch recovery floors and the visible panel.

## The outage exception

`FilterSync.guardCheckInsUnavailable` is true while a remembered locked
authority cannot be reached (`status == nil` and the last confirmed authority
lock is still in memory). In that state an absent stamp is unknown, not
missing; the guard returns `attention` with no deadline. Without that
distinction an IPC hiccup would close every linked browser on the Mac. A
standard profile that independently confirms loss still counts during an
outage.

## Private windows (added 25 November 2026)

### The hole

Chromium keeps an extension out of Incognito windows until the person turns on
"Allow in Incognito" on the extension's details page. Hisn's extension is
`"incognito": "spanning"`, so when it is allowed one worker covers both kinds of
window; when it is not, a private window has no Hisn inside it while the
extension keeps checking in from the normal windows. Before this change the
guard read that heartbeat as full coverage. A linked browser one shortcut away
from an unprotected window was "connected".

### The evidence

On every heartbeat the extension sends `incognitoAllowed`
(`chrome.extension.isAllowedIncognitoAccess`, `extension/worker/native.js`),
omitted when the API is missing or does not answer in a second. The bridge
records it per browser process (`ExtensionPresence.record`), and now also
stamps WHEN this process gave that answer (`extensionIncognitoSeen.process:…`).
The guard reads only the exact process's answer and requires the stamp to be
as fresh as a live heartbeat (`staleAfter`) and later than the process's launch.

Neither side can see whether a private window is actually open: the extension
is not inside a window it is not allowed in, and the app has no window-level
view of a browser without new Accessibility/Automation permissions. So the
rule judges the open door, not the window.

| Evidence for this process | Outside a lock | During a lock |
|---|---|---|
| allowed in Incognito | nothing | nothing |
| a managed policy turns private windows off (`IncognitoModeAvailability = 1`, read with `CFPreferencesAppValueIsForced`) | nothing — there are no private windows | nothing |
| explicitly NOT allowed | 5-minute countdown (`warnPrivateWindows`), then close | 2-minute countdown (`warnPrivateWindowsLocked`), then close |
| no answer (older extension, stale or pre-launch answer, pre-stamp bridge) | shown as a gap with a notification, no closure | 5-minute countdown, then close |

All private-window countdowns are floored at `launchGrace` after a launch or
wake, like the silent-extension countdown, because the fix is a switch inside
the browser and a closed browser cannot be fixed.

A silent or removed extension is judged first; the private-window rule applies
only while the extension is otherwise healthy.

### Why these timings

- **Explicit "not allowed" is always enforced.** The guard is continuous, not a
  lock feature: switching the extension off closes the browser at any time,
  and a private window without the extension is the same escape. The fix is
  one switch, and the panel's button opens Hisn's page in that browser's
  extensions settings (`chrome://extensions/?id=<id>`, `edge://` for Edge), so
  enforcing it costs the person one click.
- **Five minutes outside a lock**, the same as confirmed profile loss: the
  browser works for normal windows, closing it costs the person their tabs, and
  the person may be mid-task.
- **Two minutes during a lock**, not one: turning the switch on reloads the
  extension, and the heartbeat that proves the fix can take up to thirty
  seconds to arrive (`BOOT_POLL_AFTER_MS`, the 30-second alarm). One minute
  leaves too little for "read the panel, click, flip the switch, wait".
- **No answer is not "allowed"**, but it is not "refused" either. Outside a
  lock it is usually an extension a version behind the app — a store update
  the person cannot make on the spot — and closing the browser every five
  minutes for that would make normal use miserable. During a lock it is
  enforced with the longer countdown. The person can always remove the
  question entirely with the private-windows profile ("Turn off private
  windows instead" on the Browsers page).
- **A deadline already shown is never pulled in abruptly.** When a lock starts
  in the middle of a five-minute warning, or the extension goes silent near the
  end of one, the shorter countdown would close at once. The session remembers
  the deadline on screen (`Session.shownDeadline`); a new, earlier deadline
  still leaves `launchGrace` from that moment, and never later than the
  deadline already shown — so alternating between reasons buys no time.

The delayed force-quit re-reads the private-window answer; allowing Incognito
in the ten seconds after a polite quit cancels the force-quit.

### What the person sees

- The floating countdown panel and the Overview: "Hisn is not allowed in
  Chrome's private windows, so a private window would open with no protection.
  Turn on "Allow in Incognito" in Hisn's details on Chrome's extensions page, or
  Chrome will close." The panel's button is "Allow Hisn in Chrome's private
  windows"; it brings Chrome forward and opens Hisn's details page.
- The Overview, for a gap without a countdown: a notice naming the browser and
  an "Open extensions page" action, plus one system notification per process.
- Browsers → open browsers: each connected linked browser has a private-window
  line — covered, turned off by policy, or not covered / not confirmed with the
  exact fix, "Open extensions page", and "Turn off private windows instead"
  (hands the existing narrow profile to System Settings for approval).

### Limits

- The incognito answer travels only through the app-group defaults, not the
  filter's code-signed check-in channel (that operation carries no field for
  it). A `defaults write` can forge "allowed" for a running process; the
  check-in itself is still verified by the authority when one is configured.
  Carrying the answer in `FilterLink`'s check-in is the next step.
- The extension id in the fix link is read from the default profile's
  preference files; when it cannot be read the link opens the extensions list.
- Edge Beta, Dev and Canary are linked browsers that read the stable
  `com.microsoft.Edge` policy domain; they are now in the private-window
  catalogue, and the narrow profile writes one payload per domain so two
  installed Edge channels cannot produce duplicate payload identifiers.
- Not exercised on hardware: opening `chrome://extensions/?id=…` from the app
  in each Chromium fork, and a real Incognito toggle reaching the guard.

## Verification

- `./test.sh macos`: policy, profile-evidence, authority and UI tests pass.
- New policy tests: `testSilenceClosesAfterItsOneMinuteWarning`,
  `testSilentCountdownIsFlooredByLaunchOrWakeGrace`,
  `testUnreadableCheckInsAreUnknownNotMissing`,
  `testForceCloseRequiresConfirmedLossOrASilentHeartbeat`,
  `testUnconfirmedProfileKeepsTheSilentCountdown`.
- `FilterActivationTests` pins the outage case: unreadable check-ins do not
  start a closure.
- Not exercised on hardware in this pass: a real Chrome alarm delay, a real
  browser closure, and a live filter IPC outage. The tests are synthetic policy
  tests, not a deployment record.
