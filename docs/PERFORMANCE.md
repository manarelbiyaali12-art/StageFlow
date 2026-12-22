# Performance

> **Status: no performance measurement of the backend has been made yet.** Nothing here may be quoted as a result.
> The backend could not be run in the authoring environment (no Maven/MySQL/Docker). Numbers below are the only ones actually measured.

## Measured (frontend build, `ng build`, production configuration)
| Version | Initial JS (raw / transfer) | Notes |
|---|---|---|
| 1.1.0 | 536.52 kB / 135.63 kB | reproduced from the zip |
| 1.2.0 checkpoint 2 | 546.05 kB / 137.74 kB total initial incl. CSS | + security/privacy screens in 3 languages, + self-hosted font CSS (font files are separate, cacheable assets, 8 woff2) |

Known opportunity: the three i18n dictionaries are in the initial bundle; lazy-loading the non-default ones would shrink it (backlog).

## Cost of the 1.2.0 session check (not measured yet)
Each authenticated request now does one extra primary-key lookup on `user_sessions` (plus the user lookup that already existed). The plan to measure it:
k6 scenarios (public offers list, login, dashboard, applications) with the session check on vs. a build without it, on the same machine, MySQL 8 in Docker, with P50/P95/P99,
error rate, CPU and DB connections recorded in this file together with the machine description. Until then the cost is unknown.
