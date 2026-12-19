# DukaanPost — release and requirements audit
Owner: Mayank Agarwal | 19 December 2026 | Native Android | Version 1.1, build 9 | main

## Release verdict
Candidate for controlled offline UX beta after CI passes. Not Play production ready and not a certification of live services. Preserve the chosen brand, app identity, existing version, free beta, no new paid APIs and owner ownership. No BYOK. Avoid destabilizing fully functioning features by gratuitous architecture rewrites.

## Original and approved requirements
| Area | Current implementation | Remaining acceptance gate |
|---|---|---|
| India-first retail/wholesale app | Android app, DukaanPost name, campaign-first home, five-step tour, brand palette and icon | Real merchant usability, localization/accessibility |
| My Shop | Acknowledged save, Home navigation, success feedback, business profiles | Actual Google login and cloud A/B accounts |
| One input, multiple platforms | Five-step campaign wizard, platform set, offer lock, language/tone, platform drafts for six channels | Connected Firebase AI response quality, model availability |
| Create workflow | New/resume, auto-saving draft, back/next, save, preview/publish, action feedback | Physical device, every flow in real configurations |
| Photo Studio | Up to six active photos, original kept, camera/picker, undo/redo, live brightness/contrast, crop/rotate, local design variants, ML subject removal when supported | Actual ML download and segmentation, device memory and receiving gallery |
| AI Connect photo | Six category-adaptive prompts, explicit external Gemini handoff, reference export, multi-import, 36-image gallery and up to six selected | Signed-in external Gemini; transfer support, real output fidelity/limits; manual submit/import, no automatic fetch |
| AI Connect content | Voice/brief improvement, selected-platform JSON, headline/caption/description/CTA/tags/SEO/poster/script, per-field regenerate, review, fallback, five imports | External model output and voice provider QA |
| Save and recover | Private per-account workspace, original images, imported response history, saved post cloud core fields, extra content sidecar on device | Multi-device sync of media, drafts and extra fields not implemented |
| Brand and exports | Branded poster PNG, caption attribution, optional logo, silent vertical MP4/slideshow and script | Physical share targets, visual export/video playback, device codec QA. Full-motion AI-generated video not implemented |
| Posting and scheduling | Android share/export, marked posted by user, approximate local reminders/calendar | OAuth and real auto-publishing, cloud schedule not implemented. No fake publication claim |
| Social profiles | Private handles/channel/business number, no passwords/tokens | No OAuth-linked publishing. Confirm device write/read |
| Advanced features | Product catalog, brand kit, calendar, draft operations, saved posts, seasonal ideas | Feedback on ease of use; exact historic numbered report not fully present |
| Monetization | Free beta, verified-owner proposal catalog, sandbox billing policy, debug-only ad demo | No live subscription/ads; price catalog not real entitlement or pricing control. Play Console/SKU, server verification and lifecycle, consent and quotas needed |
| Owner AI configuration | Firebase Remote Config client defaults and reviewed template | Merge and publish owner-approved live template, verify real fetch/activation. No live deployment in this audit |
| Database | Owner-scoped Firestore shops/posts/reports/social/test-entitlement and app_config catalog, default deny, bounded fields and types | Local rules and emulator are not proof of deployed rules. Verify exact live project and real cross-user access and App Check policies |
| Compliance | In-app verified account deletion, reporting, policy and external deletion sources | Publish/review current policy including AI Connect, verify hosted links, Data Safety/AI reporting workflow, Play and Indian legal review |
| Play distribution | Build/debug/lint/fixture release bundle CI, separate offline preview package | Signed production AAB with owner held keys, live Firebase config and Play Integrity; physical tests and required Play testing/review |
| Ownership and spend | main branch; no new paid feature activated, no change to account ownership or revenue | Owner controls keys/console and decides spend. Review private repository/IP before commercial sale |

## Build 9 corrections
- Reject missing/malformed per-field AI content or non-selected platforms; omit invalid optional fields rather than wiping approved content. Null and numeric values cannot become hashtags/SEO strings.
- Preserve additional AI content when saving to the library, in a separate atomically written, bounded, account-scoped local file. Restore into the editor, expose a readable/copyable Saved Posts dialog, remove file upon post/account deletion, and disclose local-only status. Existing Firestore payload and deployed rules need no migration for this fix.
- Remove inactive hashtag chip actions; keep actual useful text. Block deletion while photo or brief processing is active. Correct in-app privacy and policy template to disclose personal Gemini handoff and local content; external-link failure no longer crashes the screen.
- Expand test coverage for malformed/omitted AI fields, sidecar storage round trip/delete/path validation, real UI save and reopen, Firestore update bypass and default deny. Existing app architecture and owner-only rules retained. No production Firebase data was changed.
- Use CI's Android compile/lint/unit/preview/release, emulator UI, Firestore emulator and Node checks. Do not infer a physical device test, live sign-in, live API call, or a release signature from green CI.

## Database/security audit
See [rules audit](firestore-security-audit.json). The repository config and Android resource both use the default Firestore database. The real local SDK configuration is not versioned. Live project settings and deployed policies require an authenticated read; never use a CI fixture against Firebase. Rate/cost controls and backend entitlement lifecycle are outstanding production design requirements; no real charges or billing activated.

## Release evidence
Look up the build 9 commit and matching push-triggered run on [GitHub Actions](https://github.com/Mayank6894/DukaanPost/actions/workflows/android-ci.yml). The preview package is distinct, signed for testing, offline, not a production APK. The CI release bundle is unsigned and compiled with a fixture. Do not upload either to Google Play.
