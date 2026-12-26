# Google sign-in and signup

P02-GAUTH extends the existing Planova session. Offline tests use synthetic credentials. Live Google verification, shared V4 migration, explicit invitation acceptance and production deployment remain open.

## Enablement after review

Both flags default to disabled. The browser button needs the public Google **web application client ID**. The backend checks that same audience. No client secret, OAuth access token, delegated Google API scopes or Gemini settings are needed.

1. Register exact authorized JavaScript origins for each approved environment, starting with http://localhost:5173 for development. Register port 5174 separately only for an approved live browser check. Port 5176 runs mocks only.
2. In the backend launch process set GOOGLE_AUTH_ENABLED=true and GOOGLE_CLIENT_ID to the web client ID. The configuration reads google.auth.enabled and google.client.id. Missing or malformed enabled configuration fails startup. Leave the test runner offline.
3. In the Vite launch process set VITE_GOOGLE_AUTH_ENABLED=true and VITE_GOOGLE_CLIENT_ID to the same public ID. Restart or rebuild Vite. Never put credentials in frontend config.
4. Keep ordinary email registration and login available. Before shared startup, coordinate V4 even when the feature is disabled. Hibernate maps the new table independently of the feature flag. Shared migrations and live calls require explicit authorization.

## Authentication

Both buttons open the official Google Identity Services popup flow. A fresh same-origin iframe gives each nonce its own SDK initialization. The script is loaded only when configured. Each challenge is issued after Origin and rate checks. It contains a random ID and nonce, with an independent 256-bit random secret in an HttpOnly, host-only, SameSite=Strict cookie named planova_g_<id> scoped to /api/v1/auth/google. HTTPS sets Secure. The backend retains the binding digest and nonce in a bounded, synchronized, process-local map. The five-minute lifetime uses a monotonic clock. A restart requires a new challenge. Separate cookies support concurrent tabs. The server rejects missing or duplicate binding cookies and consumes a matching challenge once, before verifying the ID token. Failures require explicit restart.

Spring Security JOSE checks RS256 using the fixed Google certificate endpoint. Connection and read timeouts are three and five seconds. Verify issuer, sole audience, authorized party when present, expiry, issue time, nonce, verified email and nonempty subject. [Google verification guidance](https://developers.google.com/identity/gsi/web/guides/verify-google-id-token) explains email authority. New accounts need Gmail or signed Workspace hosted-domain evidence, a valid normalized email and a name of 2–100 characters. Ineligible profiles can use email registration. No password or name is fabricated.

Resolve returning accounts by provider and case-sensitive subject. Ignore name and email changes. A matching email alone never links an identity. Enforce limits against the stored address for returning identities. Verify credentials before opening the service transaction. Atomic inserts and uniqueness checks protect registration races. A lost race can return 409. Roll back the entire creation if identity, session or commit fails. Return only Planova tokens after commit. No automatic authentication retries.

## Deployment boundaries

Prefer a same-origin HTTPS /api proxy. Validate trusted forwarding, actual peer address, Origin, Set-Cookie handling, CSP, popup headers and mobile browser behavior before release. Production origins and production Planova signing keys remain unconfigured. Cross-origin requests would require explicit origins, credentialed CORS and preflight tests. Never use wildcard credentials. A genuinely cross-site frontend would need separate approval for SameSite=None with Secure, CSRF review and third-party cookie tests. Strict cookies currently assume a same-site topology. The single-instance limiter and challenge store reset on restart. Coordinate shared state before scaling out.

## Acceptance gates

- Review the [API](API.md), [database](Database.md), migration and rollback evidence. Apply no shared migration without approval.
- Complete P01-07 schemas, generated examples and CI checks before live UI integration. Use the [offline request examples](GoogleAuth.postman_collection.json) only with synthetic values. Do not save a real ID token to Postman.
- With explicit provider authorization, verify popup initialization, cancellation, expiry, consent, new and returning accounts, conflict rejection, profile preservation, refresh, logout and multiple tabs. Test real key retrieval, audience mismatch and unavailable-provider behavior separately.
- Finish invitation acceptance in the membership module. Authentication preserves the pending token in memory but grants no role or membership.
