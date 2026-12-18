# DukaanPost December 2026 pilot release

Goal: a lean Android internal testing launch in December; public Play Store production depends on verified builds, device tests, owner accounts, data-handling requirements and Play review.

## Implemented in this iteration
- Merged development history with main; preserved Expo prototype instead of mixing incompatible roots.
- Native branded indigo/teal interface, original shop/send mark, "One Input. All Platforms."
- Batch platform drafts, YouTube Shorts scripts, explicit exact offer field, honest partial failure state.
- Real photo fit and shared preview renderer, three poster formats, branded PNG download and share copy, silent 7-second MP4 clip, calendar hand-off for reminders.
- Local device storage for saved product photos; no stale photo from another generated draft.
- Release signing no longer uses debug configuration. Production sign-in, App Check and app identity still require owner verification.

## Acceptance gates (not yet verified)
- Install debug build on a real Android 26+ device and test Google auth both fresh and returning users, with correctly configured App Check.
- Test AI for Hindi/English/Hinglish, all platforms, partial failure, photo-only, inaccurate model output corrections, exact merchant offer, all poster sizes, long names/phone/Devanagari, save/reopen/delete, PNG export and MP4 playback/sharing in actual receiving apps. Test on at least an older low-memory and a current device.
- Run rules emulator suite and verify cross-account isolation; deploy reviewed rules to the named project.
- Test photo-only local persistence, logout/login and account deletion. In-app deletion with fresh Google confirmation is implemented but untested; implement the external request page before public release.
- Owner to supply Firebase configuration, verified Play Console account, release/upload keystore, signing fingerprints, privacy policy and support contact. Keep credentials and owner account private; never commit signing passwords.
- Prepare Play Store listing assets (icon, feature graphic, screenshots, accurate description), Data Safety, ads declaration and content rating.
- Ensure backend cost alerts, appropriate rate/usage controls and Firebase App Check before opening access to unknown users.
- Play internal test then closed test where required. Do not promote an unverified APK.
- No subscription/advertisements in the pilot; implement Play Billing, server-side entitlement/credits verification, AdMob consent and throttling before paid/public monetization.
- Direct API publishing/scheduling requires official channel authorization, tokens and platform review. Native share and calendar reminders are not automatic posting. Full-motion AI video and support for video/banner input remain follow-on work.

## Suggested target windows
18–20 Dec: merge, code and validate compilation.
21–24 Dec: owner Firebase and release-account setup, emulator and real-device testing.
25–30 Dec: internal Play testing / closed test setup if all gates pass.
Production: after the applicable closed testing period and Play review; not a guaranteed December public launch.
