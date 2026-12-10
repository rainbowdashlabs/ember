# Passwords and secrets

How a password is stored, checked against known leaks and replaced, how one-time passwords work for people without mail, and which server secrets protect the tokens in the database.

## What it is

- **One hasher, several algorithms.** `auth/PasswordHasher` hashes every new password with `auth/BCryptSha256Algorithm` (`bcrypt-sha256`: SHA-256 first, then BCrypt) and still verifies the older `auth/BCryptAlgorithm` (`bcrypt`). The stored text is `auth/PasswordHash`, `{algorithm:hash}`, so the algorithm travels with the hash. The SHA-256 step exists because BCrypt silently cuts its input at 72 bytes, which would let two long passphrases with the same start both work.
- **Old hashes are upgraded on sign-in.** After a password proves right, `feature/account/service/AuthService.login` asks `PasswordHasher.needsRehash` and writes a new hash with the current algorithm. Nothing else migrates hashes, so an account that never signs in keeps its old one.
- **The policy is short.** `auth/PasswordPolicy` requires at least 12 characters and sets no maximum. `AuthService.validateNewPassword` applies it together with the breach check to every new password; dev and demo instances skip both, so seeded accounts can use short passwords.
- **Known leaks are checked twice.** `auth/HibpClient` asks the Have I Been Pwned range API with only the first five characters of the password's SHA-1, so the password never leaves the server. It fails open: an outage or an error counts as "not leaked", so the third-party service can never block a sign-in or a password change.
  - When a password is set, a leaked one is refused (`SetPasswordOutcome.PASSWORD_BREACHED`, `ChangePasswordOutcome.NEW_PASSWORD_BREACHED`), and the form shows the refusal.
  - After a successful sign-in, `auth/BreachCheckWorker.enqueueCheck` runs the check on a virtual thread so the sign-in response is not delayed, at most once per `auth.hibp.staleAfterDays`. A leaked password sets `force_password_change`, and the next sign-in sends the member to `/set-password` before there is a session. Dev and demo instances skip it.
- **One-time passwords** are for people the instance cannot send a link to (no mail server, or no working address). `feature/account/service/OneTimePasswordService` issues them: an instance administrator for any account but their own (`/admin/accounts/{id}/one-time-password`), a station administrator only for an account that belongs to their station alone (`/members/{accountId}/one-time-password`). `auth/OneTimePasswords.generate` draws sixteen characters in four hyphenated groups, without the characters that are easy to misread. The password is shown once, stored as a hash, works for seven days (`OneTimePasswordService.VALIDITY`), and its first sign-in asks for a new password.
- **Tokens are hashed with a pepper.** `auth/TokenHasher` stores session tokens, reset, verification and similar bearer codes as HMAC-SHA-256 with the server secret `auth.tokenPepper`. A leaked database alone yields no usable token. Every lookup by token goes through `TokenHasher.hash` first.
- **Secrets are generated on first start.** `auth/SecretsInitializer.ensure` runs before the services that read them. A production instance with an empty `auth.tokenPepper` or `auth.twoFactor.secretKey` (the key that encrypts authenticator app secrets) gets a fresh random value, written back to `config.yaml`. Dev and demo runs keep fixed placeholders instead. The key that encrypts other stored credentials is separate: `storage.credentialEncryptionKey`, or a key file generated in the data directory.

## Operators

The relevant settings are `auth.hibp.enabled`, `auth.hibp.staleAfterDays` (30), `auth.hibp.endpoint` and `auth.hibp.timeoutSeconds` (5) for the leak check, `auth.tokenPepper` and `auth.twoFactor.secretKey` for the server secrets, and `storage.credentialEncryptionKey` for stored credentials. The leak check settings can also be changed on the instance security settings screen. Changing `auth.tokenPepper` makes every stored token unusable, which signs everybody out; changing `auth.twoFactor.secretKey` breaks every enrolled authenticator app.

## Checklist: a new way to set or check a password

1. Hash with `PasswordHasher.hash`, never with an algorithm class directly, so the default stays in one place.
2. Validate a new password with the shared rule. `AuthService` already does this for every path a person chooses a password on (set, reset, change); a new path goes through `AuthService` rather than writing the credential itself. A one-time password is the exception: it is generated (`OneTimePasswords.generate`) and skips the check, and the person's own password is checked at the forced change on first sign-in.
3. After a successful check by password, upgrade the hash (`needsRehash`) and queue the breach check, as `AuthService.login` does.
4. A new kind of bearer token is stored as `TokenHasher.hash(token)` and looked up the same way. Example: `AccountRepository.touchSession`.
5. Tests use `TokenHasher.forTesting(pepper)` for a deterministic hash.

## Traps

- **A password check that bypasses `AuthService`** skips the rehash and the breach check.
- **The breach check is off locally.** Dev and demo skip both the length rule and the leak check, so a story that relies on a refusal cannot run there; test it in `AuthService`'s unit tests.
- **The leak check fails open.** A lookup that times out counts as "not leaked", so a test that expects a refusal needs a stubbed `HibpClient`, not the real service.
- **A raw token in a log line or a column** defeats the pepper. Only the hash is stored, and only the hash is logged.
