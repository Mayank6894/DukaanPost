# DukaanPost — One Input. All Platforms.

Android-first AI marketing assistant for Indian retailers and wholesalers. The native Kotlin / Jetpack Compose app at the repository root is the primary project. The merged Expo prototype is retained in `legacy/expo` for reference only. Its original planning documents are under `docs/legacy`.

## Current beta — version 1.1 (build 9)

The user-facing release name remains 1.1. Build 9 is a maintenance and verification build on main; see [final release audit](docs/FINAL-AUDIT.md) and [AI Connect](docs/AI-CONNECT.md).

## MVP implementation
- Select one or multiple social channels, enter a product brief and optional exact offer, attach a real product photo, and generate separate AI drafts in English, Hindi or Hinglish.
- WhatsApp, Instagram, YouTube Shorts, Facebook, Google Business Profile and SMS/flyer copy; Instagram and YouTube scripts are generated as text.
- Edit posters and captions; square, feed and vertical PNG formats; exact export preview; device-generated silent seven-second vertical MP4 poster clip.
- Share through Android's share chooser, export PNG to the selected location, create calendar posting reminders (user confirms timing). No automatic publishing is claimed.
- Saved texts and shop profile in owner-scoped Firestore; campaign drafts, product photos, imported AI images, response history, and additional saved AI content stay on this device, not synced. Free exports carry Made with DukaanPost; merchants must verify AI copy before publishing.
- AI Connect prepares six category-specific photography prompts, sends an explicit handoff to the external Gemini app/browser, imports selected images and maps reviewed multi-platform JSON text. No BYOK, private-chat access or paid image API.
- Google Sign-In, in-app account deletion with fresh Google confirmation, Firebase AI Logic, and Firestore access rules. A live Firebase project and App Check configuration are required.

## Build and test
1. Install Android SDK 36 and JDK 21, and use the checked-in Gradle wrapper.
2. The owner’s live Firebase project is `dukaanpost-f9f5f`: Android registration, Google sign-in, Mumbai Firestore and its rules, and Gemini API are provisioned. Follow [live setup and environment validation](docs/LIVE_FIREBASE_SETUP.md). Provide your own Firebase Android app's `app/google-services.json` (not committed) matching existing application ID `com.aistudio.dukaanpost.mkrtxz`, enable Google Sign-In, configure OAuth signing fingerprints, AI Logic and App Check, and configure the named Firestore database in the existing resource/config files. Do not use the compile-only CI fixture with a real deployment.
3. Run `bash gradlew :app:assembleDebug :app:lintDebug :app:testDebugUnitTest`.
4. With Node and Java, run `npm install` then `npm run test:rules` for Firestore emulator tests. This uses a separate demo configuration; deploy rules to the correct production database only after passing.
5. See [release checklist](docs/DECEMBER_RELEASE.md). Do not use debug signing for release.

## Status
CI tests compile and exercise an isolated preview; physical-device and live service acceptance remain required. No Play Store launch, real subscription, production ads, full-motion AI video or automatic social publishing is claimed. External account deletion instructions and policy source exist; confirm the hosted revision before production. The user owns the project and monetization.

### Owner launch and compliance (December 2026)
The updated native Android home provides a simple campaign-first layout. AI campaign generation batches the requested channels, content reporting is stored with owner isolation, and the Plans screen is free by default. Optional debug-only billing verification requires an owner-configured Play test product and Firebase Functions. Read [Play compliance and integration setup](docs/PLAY_COMPLIANCE.md). Public policy/support pages under legal-site are templates gated on verified operator details. The previous hosted revision must be checked against the updated source before production. No real payments or ads are enabled.

### Android phone preview
Download the distinct offline APK from the latest successful [Android and Firestore checks](https://github.com/Mayank6894/DukaanPost/actions/workflows/android-ci.yml) artifact (DukaanPost-Preview). See [phone preview and owner Firebase setup](docs/PHONE_PREVIEW.md). It is explicitly local-only and must not be published to Play.

### Approved brand
H-1 is the selected storefront/send mark: Midnight Navy #12233B, Champagne Gold #D5B675 and Warm Ivory #FAF5E9. The native Android icon, light/dark theme, onboarding, home and preview use this palette. The legal website templates match it. Support: mayank.agarwal6894@gmail.com (owner-confirmed); public policy deployment still requires verified processing/retention and effective date.

## Live Firebase environment
Use the owner’s project `dukaanpost-f9f5f`; native Android does not use a standalone Gemini API key. The authenticated configuration preflight and manually triggered private live APK workflow are documented in [Live Firebase Setup](docs/LIVE_FIREBASE_SETUP.md). Keep all actual config and private debug signing material outside Git.
