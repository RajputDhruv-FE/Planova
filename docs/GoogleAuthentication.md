# Google sign-in and signup

P02-GAUTH-R uses the server-side authorization code flow with OpenID Connect. The browser discovers availability through GET /api/v1/auth/providers and uses ordinary navigation. Only Spring Boot receives Google client configuration. This feature requests openid, profile and email. Drive, Calendar, Gmail, offline access, account linking and unlinking remain outside scope.

## Protocol

1. On login and registration, the Google button navigates to http://localhost:8080/oauth2/authorization/google in local Vite development. A pending invitation opens this URL in a popup with a fresh 32-character hexadecimal popup identifier. No invite data is sent.
2. Spring Security creates state, OIDC nonce and S256 PKCE. The server stores the authorization request with its verifier, popup correlation and a digest of a separate random browser secret. A unique host-only cookie per attempt is HttpOnly, SameSite=Lax, scoped to /login/oauth2/code/google and valid for 300 seconds. Lax permits the cross-site top-level GET callback. Browser binding and state must both match. Successful consumption clears that cookie and atomically removes the record, including on provider cancellation. Unfinished records expire in five minutes. The bounded store holds at most 10,000 entries and resets on restart.
3. Google redirects to exactly http://localhost:8080/login/oauth2/code/google. Spring exchanges the single-use code server-side with client authentication and the verifier. The token request has three-second connect and five-second read limits. OIDC validates the signed token, issuer, timestamps, audience and nonce. Planova checks subject, authorized party where present, verified email, audience and profile eligibility. There is no extra UserInfo call. No Google authorized client, provider token or Spring login session is retained. Never log callback query strings, cookies, tokens, client configuration or raw provider errors.
4. ExternalIdentityService resolves GOOGLE plus the case-sensitive verified subject. Existing Planova names and emails are preserved. Eligible new accounts require Gmail or signed Workspace hosted-domain evidence, a valid email and a name of 2–100 characters. Equal email never links accounts. User, identity and Planova refresh session creation share one transaction. A failed insert rolls back. V1–V4 are unchanged.
5. A successful callback writes the normal HttpOnly SameSite=Strict Planova refresh cookie on /api/v1/auth. It redirects with HTTP 303 to the fixed http://localhost:5173/auth/callback destination carrying only an allowlisted result and optional popup correlation. No Google or Planova token is placed in a frontend URL. The browser restores through POST /api/v1/auth/refresh once, even without a session hint. Only an in-memory Planova access token is used. The completion route strips its query from history.
6. With an invitation, the original tab retains its fragment token in memory. The popup posts a result only to the exact frontend origin. The opener checks origin, source window, message type and attempt ID before restoring. A blocked, cancelled or disconnected popup offers recovery in the original tab. Do not reload that tab unless you can reopen the original invitation. Membership requires explicit acceptance and a server-side email check in the pending invitation module.

## Security boundaries

The two-route Spring chain runs at order 1 and is inactive when no Google web registration exists. The current registration is limited to dev/local profiles on localhost port 8080 with a loopback peer. The callback is a cross-site GET guarded by browser binding and state. Start rejects cross-site fetch metadata and arbitrary destinations. Password login, refresh, logout and protected API methods keep existing Origin and bearer controls. Authorization starts have a separate 60-per-peer five-minute budget. The callback charges the login peer before exchange and the account after verification, sharing 60 per IP and 10 per normalized account over five minutes with password login.

The current local URIs deliberately do not enable production. Vercel and Render on unrelated sites can break Strict refresh cookies and browser third-party cookie rules. Prefer a same-origin HTTPS reverse proxy with approved fixed callback and frontend destinations, Secure cookies, trusted proxy forwarding and tested popup/COOP behavior. Proxy /api, /oauth2 and /login/oauth2 correctly. Never infer return destinations from caller headers. Separate origins require explicit credentialed CORS and preflight verification. CORS alone cannot make Strict cookies work cross-site. Do not relax SameSite or enable production without review. Before scaling, coordinate shared state and login budgets.

## Local live check after separate authorization

Complete the P01-07 integration gate and verify that isolated tests passed first. Use a controlled account. A successful new sign-in creates a local Planova user. Keep browser traces, screenshots of credentials, token logging and verbose network diagnostics off.

1. Use Java 21, Docker Desktop and the documented local database configuration. In the private root .env, enable GOOGLE_AUTH_ENABLED=true and provide GOOGLE_CLIENT_ID and GOOGLE_CLIENT_SECRET for the same web application. The startup script reads them conditionally. Never place the secret in Vite configuration or a command. Restart the backend after changes. The default for missing or disabled configuration is off. An enabled incomplete configuration fails startup.
2. Confirm the authorized Google callback URI exactly matches http://localhost:8080/login/oauth2/code/google including case, port and absence of a trailing slash. Use localhost throughout the browser flow.
3. From the repository root, start the local database and backend in one PowerShell terminal. Local startup runs any pending local migrations through V4. The unqualified backend script selects shared dev, which requires separate authorization and verification of V4.

```powershell
.\scripts\Start-Database.ps1
.\scripts\Start-Backend.ps1 -Profile local
```

4. In another terminal at the repository root, check the public capability, then launch Vite. Expect google=true.

```powershell
Invoke-RestMethod http://localhost:8080/api/v1/auth/providers
Set-Location frontend
npm.cmd run dev
```

5. Open http://localhost:5173/login and select Continue with Google. Verify only the three identity scopes, return to /profile and the correct authentication method. Edit the name, reload, sign out and sign in again from /register. Confirm the original account and edited name are preserved. Verify cancellation, password-account conflict and ordinary password login independently.
6. With an authorized invitation fixture, verify the popup and original-tab continuation. Full membership acceptance remains pending. Record only sanitized results. Shared development startup, shared migrations and production deployment require independent authorization.

See [API](API.md), [OpenAPI](GoogleAuth.openapi.json), [testing](Testing.md) and [verification](TechnicalVerification.md).
