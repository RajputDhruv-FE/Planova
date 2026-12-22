# P02-03 · Logout, profile and password

Explicit backend assignment on feature/p02-01-registration from develop 75b0995. Local, unmerged, awaiting review. Agent Kit #4 integrated. Keep 8A.12 acceptance separate pending both onboarding records. Foundation criteria 7.6–7.9 remain unmapped.

Public POST /api/v1/auth/register takes name, email and password. See [API](API.md) for validation and 400/409/422 problems. Returns 201 id (string), name, normalized email and version. No automatic login. The future client should handle duplicate and field errors and require separate login. No frontend work performed.

Transactional insert with BCrypt cost 12 and atomic email uniqueness. V2 creates users. Test profile only verified against isolated PostgreSQL. Shared dev needs separately approved migration before use. See [verification](TechnicalVerification.md) for MockMvc and regression evidence.

P02-02 adds public POST /api/v1/auth/login with email and password and POST /api/v1/auth/refresh with a single-use cookie. Both require Origin. See [API](API.md) for 200 responses and 400/401/403 errors. Keep access tokens in memory, send credentials, serialize refresh and sign in again after failed rotation. V3 depends on V2. Both remain local. Test with the [Postman collection](Planova-Auth.postman_collection.json).

P02-03 adds bearer-authenticated GET /api/v1/auth/me, PATCH /api/v1/auth/me (name and version) and POST /api/v1/auth/change-password (currentPassword and newPassword). POST /api/v1/auth/logout uses Origin and the refresh cookie. See [API](API.md) for validation and 400/401/403/409/422 responses. Handle stale versions by reloading. Discard access tokens on 204 and sign in again after password change. No new migration, frontend changes or deployment. See [test evidence](TechnicalVerification.md).

Review P02-03 before publication. P02-04 rate limits and remaining cookie protection checks are pending. No publication, external provider tests or shared database action authorized. Keep temporary review routes until deployment preparation.
