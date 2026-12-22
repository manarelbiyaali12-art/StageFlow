# StageFlow — End-to-end tests (Playwright)

28 tests in 7 files drive a real Chromium against the real stack: journeys, roles, IDOR, session expiry, e-mails (read from Mailpit's API),
real time (SSE), accessibility (axe, WCAG 2.2 AA rules), responsive/RTL, console errors / CSP, Smart Match 2.0.

## Against the development servers
1. MySQL on a **fresh database** and Mailpit:
   ```powershell
   docker run -d --name sf-mysql -e MYSQL_ROOT_PASSWORD=root -e MYSQL_DATABASE=stageflow -e MYSQL_USER=stageflow -e MYSQL_PASSWORD=stageflow -p 3306:3306 mysql:8.4
   docker run -d --name sf-mailpit -p 1025:1025 -p 8025:8025 axllent/mailpit:v1.34
   ```
2. Backend with the demo seed: `cd backend; $env:DEMO_MODE="true"; mvn spring-boot:run`
3. Frontend: `cd frontend; npm start` (port 4200, proxies `/api` to 8080)
4. Run:
   ```powershell
   cd e2e
   npm ci
   npx playwright install chromium   # first time only
   npx playwright test
   ```

## Against the Docker stack (what CI does)
```powershell
docker compose up -d --build --wait
cd e2e
$env:E2E_BASE_URL="http://localhost:8081"; npx playwright test
```

Several tests change data (drag & drop, invitations, status changes): **start from a fresh database** before re-running the whole suite
(`docker compose down -v` for the Docker stack). With `CI=true`, an HTML report (`playwright-report/`) and JUnit XML (`test-results/junit.xml`) are written.
