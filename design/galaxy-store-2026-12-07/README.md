# Galaxy Store: what to do (7 Dec 2026)

Unlure and Hisn on Samsung's Galaxy Store, next to Google Play.

## Built in the app (uncommitted)

One switch makes the Galaxy version: `-PhisnDistribution=galaxy`.

- **Payments:** Plus is sold through Samsung In-App Purchase, by way of RevenueCat
  (`purchases-store-galaxy` 11.7.0). Code: `android/app/src/generalGalaxy/.../RevenueCatSetup.kt`.
  Debug builds use Samsung's test mode, so nothing is charged. Release builds charge for real.
- **No Galaxy key, no Plus:** a Galaxy build without `unlureRevenueCatGalaxyKey` hides Plus,
  like the direct build. It never falls back to Google Play billing.
- **Superwall is off** in the Galaxy build, because it can only buy through Google Play.
  Only the app's own paywalls show there.
- **Wording:** every "Google Play" on screen becomes "Galaxy Store" (prices, renewal lines,
  cancelling, "Unlure on Galaxy Store"). In Hisn too.
- **Links:** "Rate us" opens the Galaxy Store app, and share links point to
  `galaxystore.samsung.com/detail/<package>`.
- **Version name** ends in `-galaxy`. The package names stay the same as on Play
  (`app.unlureAddiction.android`, `app.hisn.android`), so a person can't have both copies installed.

Build commands (from `android/`):

```bash
./gradlew :app:bundleGeneralRelease -PhisnDistribution=galaxy -PunlureRevenueCatGalaxyKey=galx_XXXX
./gradlew :app:bundleHisnRelease -PhisnDistribution=galaxy
```

## What the owner does

1. **Seller account:** sign up at seller.samsungapps.com with the business email. Then ask for
   **Commercial Seller** status (bank and tax details). Paid items need it.
2. **Make the app** in Seller Portal: Unlure first, with package `app.unlureAddiction.android`.
3. **Upload a Galaxy build.** The In-App Purchase tab won't work until a build containing Samsung IAP is
   uploaded. It doesn't have to be sent for review yet.
4. **Make the Plus items** (In-App Purchase tab → Add New Product → Subscription). Give them the
   **same product IDs as on Google Play**, set the price and period, save, then press **Activate**.
   RevenueCat can't see inactive items.
5. **Service account:** make one in Seller Portal and keep its ID and private key.
6. **RevenueCat dashboard:**
   - Add a *Galaxy Store* app with package `app.unlureAddiction.android`, then paste the service account ID
     and upload the private key.
   - Under Products → Galaxy Store tab, add each Samsung product.
   - Attach each product to the `plus` entitlement, and add it to the current offering.
   - Copy the Galaxy public key (`galx_…`) and give it to the build as `unlureRevenueCatGalaxyKey`.
7. **Test on a real Galaxy phone** signed in to a Samsung account. Samsung payments do not work on an
   emulator. Use a debug build (test mode) first.
8. **Store page:** icon, screenshots, short and long description, privacy policy link
   (unlure.app/privacy), age rating. Reuse the Play listing.
9. **Review notes for Samsung:** say clearly why the app needs the VPN, the accessibility service, and the
   "Protection held" page on uninstall/force stop. Reuse the Play disclosure text. Expect questions.
10. **Hisn:** no payments, so it only needs steps 2, 8 and 9 (package `app.hisn.android`).

## Not done or not known yet

- **Free trials and the gift month:** Samsung products come without Play's base plans and offers.
  The Galaxy build shows each plan at its plain price, with no "days free" line. If Samsung's own
  free trial is turned on in Seller Portal, the app does not show it yet.
- **Samsung payments:** never tested with a real purchase (no Galaxy phone or Samsung keys here).
- **Installs from Galaxy Store:** the self-protection install check only watches the Play Store's
  Install button. It does not watch Galaxy Store's (pre-existing, same in the Play build).
- **Play vs Samsung subscriptions:** someone who pays on Play and then installs from Galaxy Store
  won't see their Plus. Each store keeps its own purchases.

## Sources

- Samsung, Integrating RevenueCat with Samsung In-App Purchase (13 Aug 2026):
  https://developer.samsung.com/galaxy-store/blog/en/2026/08/13/integrating-revenuecat-with-samsung-in-app-purchase-for-galaxy-store-applications
- RevenueCat Android install (Galaxy section): https://www.revenuecat.com/docs/getting-started/installation/android
- Samsung IAP FAQ (third-party payments still allowed, Samsung IAP recommended): https://developer.samsung.com/iap/faq.html
- Galaxy Store distribution guide: https://developer.samsung.com/galaxy/distribute/distribution-guide
