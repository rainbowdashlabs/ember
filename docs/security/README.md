# Security

How a request proves who sent it, and the mechanisms a feature relies on without building them again. Paths are relative to `src/main/java/dev/chojo/ember` unless they start with `frontend/` or `src/`.

| Page | Covers |
|---|---|
| [Sessions and access](sessions.md) | From the sign-in cookie to a route's handler: session, CSRF token, station of the tab, roles, rate limits, response headers |
| [Second factor, passkeys and step-up](step-up.md) | Authenticator apps, security keys, backup codes, remembered devices, passkeys, and the fresh proof sensitive routes ask for |
