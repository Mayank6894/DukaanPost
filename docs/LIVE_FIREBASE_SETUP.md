# DukaanPost live Firebase beta — 18 December 2026

## Console provisioning already performed
- Owner Firebase project: `dukaanpost-f9f5f` (number `327432471833`), Spark (no billing account).
- Android: `com.aistudio.dukaanpost.mkrtxz`, nickname DukaanPost Android.
- Google authentication provider enabled; public name DukaanPost and owner support email configured.
- Firestore Standard, `(default)`, Mumbai `asia-south1` (location is permanent); deployed repository owner-isolation rules from `firestore.rules`.
- Firebase AI Logic Gemini Developer API enabled, App Check enforcement for AI; optional AI monitoring off.
- Hosting site deployed: `https://dukaanpost-f9f5f.web.app`. Privacy, terms, and account deletion routes verified anonymously.
- Dedicated owner test certificate SHA-1 and SHA-256 registered; refreshed Android SDK config validated against the test signer.
- Android App Check Play Integrity provider registered. AI Logic enforcement remains enabled.
- A private live-config APK was assembled and its owner test signing certificate and package verified. A temporary App Check debug token was exchanged successfully (HTTP 200); Gemini 4 Hydrogen returned valid campaign JSON (HTTP 200) on a synthetic request. The temporary token was revoked. Device verification of Google sign-in, Firestore isolation and the AI Studio screen remains required. No paid Cloud Functions, ads or subscriptions activated.

## Environment, local testing and signing

The native Android app has no Vite environment or standalone Gemini API key requirement. Do not place an AI Studio key in `.env`, Gradle, manifest, Android strings, or source control. Firebase AI Logic proxies the Gemini Developer API. The old Expo source under the archived branch is not the native application.

1. On a trusted computer with Android Studio, JDK 21 and Android SDK 36, generate or use a dedicated owner-held **debug-only** signing key. Ensure the same key is used for all beta APK builds; never use the production/upload key here.
   ```sh
   mkdir -p "$HOME/.android"
   # Only run if the existing debug keystore does not exist:
   keytool -genkeypair -v -keystore "$HOME/.android/debug.keystore" -storepass android -keypass android -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 3650 -dname "CN=DukaanPost Test"
   keytool -list -v -keystore "$HOME/.android/debug.keystore" -storepass android -alias androiddebugkey
   ```
2. In [Project settings](https://console.firebase.google.com/project/dukaanpost-f9f5f/settings/general), Android app, register the displayed SHA-1 and SHA-256. Download the refreshed `google-services.json` into `app/`. It is ignored by Git. Do not use the compile fixture.
3. Run `node scripts/prepare-firebase-android.js`; optional `DUKAANPOST_EXPECTED_SHA1` verifies the certificate against the downloaded OAuth configuration. Then run `bash gradlew -PdukaanpostTestKeystore="$HOME/.android/debug.keystore" :app:assembleDebug :app:lintDebug :app:testDebugUnitTest`. Install debug APK on a trusted physical Android or emulator with Google Play services.
4. For CI, add the full JSON as repository Actions secret `FIREBASE_GOOGLE_SERVICES_JSON` and base64 of this private debug keystore as `DUKAANPOST_TEST_KEYSTORE_BASE64`. Never post the contents in chat, commit them, or expose them publicly. Run [Owner live Firebase APK](https://github.com/Mayank6894/DukaanPost/actions/workflows/live-apk.yml) on main. The workflow rejects wrong project/package, missing OAuth and mismatched signer; uploads the APK only when repo is private. For a public repo use local APK build. A successful build is not proof of live services working.
5. On the owner-only debug APK, sign in with the owner Google account, open Home > Plans & billing, and use **Owner test device** > **Check AI connection**. If the test installation is not activated, copy the device-local token via the private activation button and paste it only in Firebase [App Check > Apps](https://console.firebase.google.com/project/dukaanpost-f9f5f/appcheck/apps), Android app menu > Manage debug tokens > Add debug token. Register the individual test device; never send a token in chat or put it in source control. Retry the connection after registration. The panel is debug-only, depends on the pinned Firebase debug SDK private storage implementation, and falls back to standard Android Studio Logcat if that changes. The release APK does not include the debug SDK or token panel. Revoke test tokens after QA. Do not disable enforcement. For production, link the Play Integrity API project through Play Console, register the Play app signing SHA-256 and test a Play-distributed release.
6. Test signed-in account A, store sample shop/profile, request a campaign using non-personal product data, save/read/delete campaigns and report inappropriate output; repeat with independent consenting account B and confirm A never sees B's data. Confirm account deletion, multi-platform exports, reminders and the onboarding tour. Test token quota/failure and network-off behavior. Verify actual provider terms and App Check before production.

## Owner-approved privacy hosting
The policy templates and builder already exist. Review the actual retention/processing details; then supply the verified `legal-site/config.json` or private `DUKAANPOST_LEGAL_CONFIG_JSON`. Build with `node scripts/build-legal-site.js` and inspect all pages before deploying.

```sh
npx -y firebase-tools@latest login
npx -y firebase-tools@latest deploy --only hosting --project dukaanpost-f9f5f
```

Deploy **hosting only**, not Functions. Verify the support page, `/privacy.html`, `/terms.html` and `/delete-account.html` anonymously before linking them inside the app or Play Console. Free Gemini usage requires non-personal, non-confidential inputs; the UI now confirms this and avoids transmitting saved contact/profile identifiers. Keep the beta India-only and 18+ for business use. See [Gemini API terms](https://ai.google.dev/gemini-api/terms) and [Firebase data governance](https://firebase.google.com/docs/ai-logic/data-governance). Legal policy must reflect real practices and receive owner/legal review before production.

## Monetization sandbox
The ordinary pilot APK and production configuration deliberately contain no Mobile Ads SDK and no live billing. For a separate owner-only debug build, `-PdukaanpostAdMobDemo=true` enables the Google demo banner with UMP privacy gating, explicitly requested by the owner from Plans & billing. No real ad IDs, payments, or revenue are enabled. Do not use this flag with offline preview or distribute such a demo as production. An approved AdMob account, own IDs, configured privacy messages, accurate Data Safety/privacy disclosures, and device testing are required before enabling ads for actual customers. See https://developers.google.com/admob/android/test-ads and https://developers.google.com/admob/android/privacy.

The Play Billing test catalog uses `dukaanpost_pro_monthly`, explicitly gated by `-PdukaanpostBillingTest=true` plus the server's test-only flag and license-test verification. No subscription purchase can grant paid Pro access until owner Play Console, test catalog, Android Publisher API, server verification/acknowledgement and entitlement lifecycle have been configured and tested. Spark does not authorize paid Cloud Functions deployment; obtain owner billing approval before any paid infrastructure.
