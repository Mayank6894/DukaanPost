# DukaanPost 1.1 — owner beta build 3
The public version name stays 1.1; the internal versionCode increments to 3 for Android in-place updates. Package and owner test signer stay unchanged.

- Tour: five original generated illustrations, same copy/steps and navigation. Compressed WebP assets are bundled offline.
- Shop: optional category defaults visibly to General retail; successful acknowledged save navigates Home and shows a snack bar.
- Campaigns: account-local autosaving draft workspace, up to five photos, camera preview, cover selection, editable generated results, AI text organization with explicit consent, optional device speech recognition. Verify every claim and offer.
- Photo Studio: ML Kit subject segmentation (beta, first model download), color replacement on cutouts, brightness/contrast, rotation and square crop, before/after, undo/redo, original kept. Generative image editing is deliberately not enabled.
- Drafts, product catalogue, brand logo/default poster theme, website/social handle, calendar, seasonal prompts and explicit share/posted-by-user states. Cloud Firestore saved campaigns and rules stay compatible, with photos and new workspace records on this device only. No automatic publishing; WorkManager reminders are approximate and may be delayed, need notification permission. Silent on-device 7-second single-poster clips or 3-second-per-photo slideshows; no licensed music or paid video synthesis.
- Free beta remains free: no real payment/ad account or paid AI media enabled. Pro prices remain proposals.
- Privacy policy template updated for speech, local workspace and reminders; deploy once owner Firebase hosting access is available.
- Verification: Android install/upgrade, sign-in, permissions, speech recognizer, segmentation, video codecs, accounts/data isolation, device restart draft recovery, notification timing and social sharing require real device testing.

## Owner-requested revision
- Offline preview now uses the same shell, screens and draft workspace as the signed-in beta. It uses local demo data and template copy, not live Gemini or Firestore. It can demonstrate the six designs but does not perform ML model downloads.
- On each new photo, generate six selectable studio layouts automatically: enhanced original, white, warm, indigo, portrait and landscape. On supported live devices, ML Kit extracts the product foreground; when unavailable, the design retains the original background and is labelled as a frame. This is real on-device composition, not generative studio photography. Original images stay intact.
- Private business social profiles store only handles/channel and business numbers. No passwords or tokens. Official platform authorization and automatic posting are not connected.
- Verified owner account can edit proposed monthly/annual prices and assign supported benefit descriptions to Free/Pro in an owner-only Firestore catalog. Actual Google Play prices and server entitlement enforcement are independent and not activated. Rules and test cases included.
- Shop save returns to Home and opens themed success confirmation.
