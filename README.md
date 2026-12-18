# DukaanPost — One Input. All Platforms.

Android-first AI marketing assistant for Indian retailers and wholesalers. The native Kotlin / Jetpack Compose app at the repository root is the primary project. The merged Expo prototype is retained in `legacy/expo` for reference only. Its original planning documents are under `docs/legacy`.

## MVP implementation
- Select one or multiple social channels, enter a product brief and optional exact offer, attach a real product photo, and generate separate AI drafts in English, Hindi or Hinglish.
- WhatsApp, Instagram, YouTube Shorts, Facebook, Google Business Profile and SMS/flyer copy; Instagram and YouTube scripts are generated as text.
- Edit posters and captions; square, feed and vertical PNG formats; exact export preview; device-generated silent seven-second vertical MP4 poster clip.
- Share through Android's share chooser, export PNG to the selected location, create calendar posting reminders (user confirms timing). No automatic publishing is claimed.
- Saved texts and shop profile in owner-scoped Firestore; saved product photos on this device, not synced. Free exports carry Made with DukaanPost; merchants must verify AI copy before publishing.
- Google Sign-In, in-app account deletion with fresh Google confirmation, Firebase AI Logic, and Firestore access rules. A live Firebase project and App Check configuration are required.

## Build and test
1. Install Android SDK 36 and JDK 21, and use the checked-in Gradle wrapper.
2. Provide your own Firebase Android app's `app/google-services.json` (not committed) matching existing application ID `com.aistudio.dukaanpost.mkrtxz`, enable Google Sign-In, configure OAuth signing fingerprints, AI Logic and App Check, and configure the named Firestore database in the existing resource/config files. Do not use the compile-only CI fixture with a real deployment.
3. Run `bash gradlew :app:assembleDebug :app:lintDebug :app:testDebugUnitTest`.
4. With Node and Java, run `npm install` then `npm run test:rules` for Firestore emulator tests. This uses a separate demo configuration; deploy rules to the correct production database only after passing.
5. See [release checklist](docs/DECEMBER_RELEASE.md). Do not use debug signing for release.

## Status
Source implementation only until CI and physical-device tests pass. No Play Store launch, subscription, ads, full-motion AI video, automatic social publishing or external account deletion page is claimed. The user owns the project and monetization.
