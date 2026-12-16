# DukaanPost — Technical Plan

## Architecture principles
- Android-first, with a path to iOS and web.
- Keep AI providers and social integrations behind replaceable server-side adapters.
- Keep secrets and provider credentials on the server, never in the mobile app.
- Prefer managed/free tiers initially; track limits and upgrade costs.
- Separate user data by account and enforce backend authorization.
- Build a working, testable slice before expanding scope.

## Proposed stack (validate versions before implementation)
- Mobile: React Native + Expo + TypeScript
- Backend: Supabase (Auth, Postgres, Storage, Row Level Security)
- Admin: lightweight web interface only when needed
- Source control: GitHub
- AI: provider-independent backend service with usage metering
- Quality: unit tests, type checks, lint, error reporting and basic analytics

Supabase is an initial preference, not a locked decision. Confirm current SDK compatibility, pricing limits, storage needs and security design before production integration.

## High-level modules
Identity; business profile/brand kit; media upload and validation; structured campaign input; AI content orchestration and metering; deterministic creative renderer; campaign library; native sharing; later billing and admin tools.

## Social platform constraints
- Use official APIs and documented permissions only.
- Meta publishing requires eligible account types, permissions and potentially app review.
- YouTube publishing requires OAuth, quota management and may require verification/review.
- Begin WhatsApp with native share intent. Do not promise arbitrary automatic posting to personal or group chats. Business Platform messaging requires compliant opt-in and approved templates where applicable.
- Keep integrations optional; core value must work if API approval is delayed.

## Security and privacy baseline
- Enforce row-level access controls for user-owned records.
- Validate uploads and restrict file types and sizes.
- Avoid logging tokens, secrets or sensitive user content.
- Provide data export/deletion.
- Use least-privilege credentials and separate development/production environments.
- Add rate limits, abuse protection and auditable credit transactions before public launch.

## Delivery phases
1. Foundation: repo conventions, app shell, environment configuration, backend decision and CI.
2. Business setup: authentication, business profile and brand kit.
3. AI Studio: product input, photo upload, structured copy generation and cost metering.
4. Creative Studio: deterministic poster templates, preview and text editing.
5. Library and sharing: save, history, download and native share.
6. Pilot hardening: tests, privacy/security review, onboarding, analytics and feedback.
7. Growth: billing, official integrations, scheduling and advanced video after validation.

## Engineering workflow
- 'main' is stable; feature work happens on 'development' and focused feature branches.
- Never commit secrets, service-role keys, signing keys or customer data.
- Test core business logic and critical flows.
- Run type checks, lint and tests before merging.
- Document environment variables in an example file with placeholders only.
- Record decisions and known limitations.
