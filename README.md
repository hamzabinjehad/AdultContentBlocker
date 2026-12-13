# Unlure and Hisn · حصن

[![CI](https://github.com/hamzabinjehad/AdultContentBlocker/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/hamzabinjehad/AdultContentBlocker/actions/workflows/ci.yml)

**Unlure** and **Hisn** share on-device tools for blocking adult content, limiting app use and reducing time spent scrolling. Hisn adds Arabic and English reminders, prayer times and a Hijri calendar. Unlure is the general edition. Look for `Unrot` in older source paths, identifiers and build targets.

[Build and test](#testing) · [Find a project](#repository-layout) · [Browse the docs](docs/README.md) · [Get support](SUPPORT.md)

Matching runs on the device. Nothing about your browsing is reported, and every
layer says plainly what it does not cover. Read [Positioning](docs/POSITIONING.md)
for why it exists and the [Threat model](docs/THREAT_MODEL.md) before changing
anything that blocks.

<p align="center">
  <img src="design/macos-unrot-2026-11-23/app-2026-11-24/unrot-today-light.png" width="620" alt="Unrot on the Mac: Today page with feed limits, a pause rule, work hours and the sprout under glass">
</p>

## One blocking system, two editions

| Platform | Shared blocking engine | How the edition is chosen |
|---|---|---|
| Android | `android/core` (DNS filter, adult-TLD and keyword guards, word and image checks, app limits, protection lock) | Gradle flavors `hisn` and `general` (Unlure) |
| iPhone & iPad | `HisnDNSProxy`, Screen Time shield and activity monitor, Safari blockers | Two Xcode projects, `HisnMobile` and `UnrotMobile`, with shared extensions. See `ios/Shared/Edition.swift`. |
| Mac | `HisnFilter` content filter, browser guard, locks | `HisnEdition` Info.plist key (`MacEdition.isUnrot`) |
| Browser | `extension/` (domain list, page text, on-device image/video checks, distraction rules) | One extension for both |
| Lists | `blocklist/` builds and signs the list. Apps bundle the copy in `seed/`. | Same list for both |

## What it blocks

1. **Adult content.** The filter uses a signed list of blocked domains, hostname terms, Arabic-aware text checks and optional on-device image checks. A [starter list](seed) works offline.
2. **Screen time.** Set daily limits, add a pause before opening an app or schedule quiet hours.
3. **Scrolling.** The feeds-only option hides home feeds and short videos while keeping links and search available.

A protection lock freezes your rules for a set time, so a weak moment cannot
undo them.

## Repository layout

| Area | Source | First stop |
|---|---|---|
| Android | [`android/app`](android/app) and [`android/core`](android/core) | [Build the app](android/README.md) |
| iPhone and iPad | [`ios`](ios) | [iOS setup](ios/README.md) · [Direct install](docs/IOS_DIRECT.md) |
| Mac | [`macos`](macos) and [`shared`](shared) | [Mac setup](docs/SETUP.md) |
| Chrome, Edge and Brave | [`extension`](extension) | [Extension guide](docs/EXTENSION_USAGE.md) |
| Domain lists | [`blocklist`](blocklist) and [`seed`](seed) | [List pipeline and verification](docs/DEVELOPMENT.md) |
| Network and device policies | [`network`](network) and [`profile`](profile) | [Network setup](network/README.md) |
| Unlure website and waitlist | [`website-unlure`](website-unlure) | [Site and Worker setup](website-unlure/README.md) |
| Hisn website, Vault and partner approvals | [`website`](website) and [`partner`](partner) | [Hisn website guide](website/README.md) |
| Paywalls | [`superwall`](superwall) | [Preview and publishing commands](superwall/README.md) |
| Design and store assets | [`design`](design) | [Design index](design/README.md) · [Unlure store listing](docs/UNLURE_STORE.md) |

For a release, check the [version record](docs/VERSIONS.md), [changelog](docs/CHANGELOG.md) and [release runbook](docs/RELEASE_RUNBOOK.md). The [documentation index](docs/README.md) separates platform guides from historical plans.

## Testing

Run these commands from the repository root. Start with the area you changed.

| What to check | Command |
|---|---|
| Python tools and signed seed bundle | `./test.sh python seed` |
| Android core with JDK 17+ | `(cd android && sh test-core.sh)` |
| Extension and packaging on macOS | `./test.sh extension` |
| Browser scanner in Chrome | `./test.sh browser` |
| Apple apps with Xcode and an iOS Simulator | `./test.sh macos ios` |
| All default suites on macOS | `./test.sh` |

Android core and browser tests run separately from the default suites. See the [development guide](docs/DEVELOPMENT.md) for prerequisites and [extension evaluation scripts](extension/eval) for corpus scoring.

## Protection layers and their limits

| Layer | Closes | Defeated by |
|---|---|---|
| DNS filter (phone, Mac, router) | Listed hosts and adult TLDs in every app | Outside DNS, a VPN or tunnel, another network |
| App guard (Android accessibility, iOS Screen Time) | Chosen apps, words on screen, time limits | Turning the permission off when no lock is running |
| Browser extension | Domains, page text, on-device image/video samples | Another browser, removing the extension |
| Mac content filter | New connections on the Mac | Admin or recovery access |
| Accountability partner | Loosening an active lock | A second device with no protection |

No setup survives someone who holds the admin, recovery or supervision
credentials. To make removal harder, use a guardian account on the Mac, a supervised iPhone or a standard user on Windows. See [Guardian mode](docs/GUARDIAN_MODE_PLAN.md).

## Privacy

Keep matching on the device. Never send a person’s attempted visits to a server. An accountability partner sees when someone requests a release, without a list of the sites they tried to open.
[Privacy policy](PRIVACY.md) · [Security](SECURITY.md) · [Support](SUPPORT.md)

## Licensing note

This project does not fork SelfControl (GPL-3.0) or copy HaramBlur’s AGPL code. See `extension/visual/notices/` and `blocklist/sources.json` for the licences of the bundled visual runtime and upstream blocklists.
