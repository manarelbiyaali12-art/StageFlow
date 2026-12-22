# Private Manar — multilingual & MFA update (2026-12-12)

## Implemented
- 974 keys per dictionary EN/FR/AR/ES (957 previous + 17 new); Spanish enabled, locale dates/units registered, route titles localized, fixes for offer labels and relative time.
- Optional local LibreTranslate connector for public offer cards (visible cards only, two client requests concurrently), offer details and company profiles. Explicit machine-translation label and original toggle; translation failure leaves original intact. The data source is the public API, not CVs, private messages, candidate records or arbitrary client text. The translation service has its own network and no published port, cache limited to 128 entries and two concurrent server requests. The original database records and matching logic are unchanged. Models and translation service have not been downloaded/run here. Names and technical skills remain original; other dynamic text (e-mails, backend error descriptions and some widgets) still needs a language/visual review.
- Private Manar profile forces MFA_REQUIRE_ADMIN=true with existing server TOTP policy and read-only secret mount. Operator enrollment is interactive, with code confirmation, a check of backend UID readability and no credentials in the ZIP. Existing database and demo volumes preserved. Recovery requires authorized local operator procedure; no self-service passkeys or recovery codes claimed.
- Public visual test matrix: 9 routes × 4 locales × 2 viewports (72 planned screenshots), plus anonymous-access checks. Authenticated views must be tested with dedicated user accounts. Tests are opt-in and not executed here.

## Evidence (new; see deliverables/validation/private-multilingual)
- TypeScript dictionary strict type check PASS with installed TypeScript compiler (not Angular compilation).
- Dictionary key parity, nonempty translations and placeholder parity PASS.
- Java offline TOTP: 15 assertions; Python enrollment: 6 RFC 6238 six-digit reference vectors.
- TypeScript syntax parsing and static private/translation config checks PASS.
- New Spring tests and Playwright scenarios prepared, not run.
- Existing real PC evidence pertains to the previous demo build, not this revision.

## Blocked / not claimed
Docker, Maven, Java 25, Node 24 and project Angular packages not available here; network DNS to npm registry failed. No full new build or browser screenshots, no live LibreTranslate model execution, no real MFA login test, no dependency or penetration-test certification. Local HTTP only; Mailpit test mailbox. Before any public launch require TLS, real SMTP, secret storage, independent audit, scanner/ClamAV, model/data validation, complete multilingual UX and authenticated E2E. Do not treat the static checks as proof of production security.

## References for optional translation
- https://docs.libretranslate.com/guides/installation/
- https://github.com/LibreTranslate/Documentation/blob/main/src/content/docs/guides/api_usage.md
- https://hub.docker.com/r/libretranslate/libretranslate/tags (v1.9.3 tag selected for reproducible local experiment; review/pin digest before production).
