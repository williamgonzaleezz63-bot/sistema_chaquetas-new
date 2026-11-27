# Runtime Validation Report

**Generated**: 2026-11-18 08:37 -05:00  
**Target**: `sistema_chaquetas-new`

## Summary

| Step | Status | Exit code | Details |
|---|---|---:|---|
| Maven tests/package | PASS | 0 | `mvn test package`; 8 tests passed |
| MySQL connection | PASS | 0 | PHP config connected to `sistema_chaquetas` on port 3306; Spring Boot/Hikari opened a MySQL connection |
| Read-only login query | PASS | 0 | Java login POST queried MySQL and rendered the expected invalid-credentials message; no database rows were changed |
| UI/CSS smoke check | PASS | 0 | Browser rendered the login page with Bootstrap and Bootstrap Icons; app CSS and CDN resources loaded |
| MySQL business-flow integration | UNVERIFIED | n/a | Orders, stock mutations, CRUD, and transactions were not exercised against live data |
| Automated browser E2E | UNVERIFIED | 1 | Playwright browser setup failed; see capability notes |

## Environment and verdict

```yaml
environment:
  docker: UNAVAILABLE - docker executable not found
  node: AVAILABLE - v22.14.0
  playwright: UNAVAILABLE - Chromium headless-shell download failed with getaddrinfo EAI_AGAIN cdn.playwright.dev
  infra-tier: FALLBACK(local MySQL) - localhost:3306 responded and both PHP and Java connected
  browser-tier: FALLBACK(integrated browser smoke check) - login page screenshot verified; no Playwright E2E
startup: PASS - mvn spring-boot:run; Spring Boot 4.1.2 started on port 8080
integration: PARTIAL - exit_code: 0 for Maven suite (8 passed); a Java read-only login query reached MySQL; business workflows remain unverified
e2e: UNVERIFIED - exit_code: 1 for Playwright setup; interactive browser screenshot only
overall: PARTIAL - database connectivity and login styling verified; full MySQL workflows and browser E2E need validation
```

## Findings

- The local MySQL listener was reachable even though the `MySQL96` Windows service reports `Stopped`. The PHP connection settings were loaded in-memory for the Java smoke run; no credentials were written to the project or this report.
- The new UI now uses the same Bootstrap and Bootstrap Icons CDN versions as the PHP views, with the original light-gray background, dark navigation, rounded/shadowed cards, and colored dashboard KPI cards.
- `npx --yes playwright install --with-deps chromium` downloaded Chrome for Testing, but failed to fetch the headless shell due to `EAI_AGAIN`. The available integrated browser rendered and captured the login screen, but this is not a substitute for the planned multi-step Playwright suite.
- Docker is unavailable, so Testcontainers/MySQL schema-fidelity tests were not run.
