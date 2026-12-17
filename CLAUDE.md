# Salon Service

Multi-salon SaaS web app for hairdressers to:
1. Track each client's hairstyle history (visits, photos, cut/colour formulas, products, notes).
2. Get AI hairstyle recommendations from a client photo + history (Claude), with a generated preview image of the client wearing each suggested style (pluggable image-edit provider).

Status: milestone 1 (foundation) done; milestone 2 tenancy & identity in place (tenant resolution, Hibernate tenant restriction, `GET /api/me`, `POST /api/onboarding/salon`). No client/visit features yet.

## Tech stack
- **Backend:** Java 25, Spring Boot 4.2 (WebMVC, Security, OAuth2 resource server, Data JPA, Validation, Actuator), Maven wrapper, Flyway, springdoc-openapi 3
- **Database:** PostgreSQL 16
- **Storage:** S3-compatible (AWS S3 in prod, SeaweedFS locally — MinIO no longer ships Docker images) via presigned URLs
- **Auth:** Spring Security + OAuth2/OIDC (Keycloak locally); the salon and role come from the `staff` row matching the JWT `sub`, not from token claims
- **Frontend:** React 19 + TypeScript + Vite 8, TanStack Query 5, React Router 8 (data mode), Tailwind 4 (shadcn/ui to add when building forms)
- **AI:** Anthropic Java SDK, default model `claude-sonnet-5-5` (vision + structured JSON output); image generation behind `ImageGenerationProvider` interface (Claude does not generate images)
- **Async:** Spring `@Async` + DB job table for image generation
- **Billing:** Stripe subscriptions + AI usage quotas
- **Infra/CI:** Docker, docker-compose, GitHub Actions, AWS (ECS/RDS/S3/CloudFront)

## Testing stack
- Backend: JUnit 5, Mockito, AssertJ, `@WebMvcTest`, `@DataJpaTest`, Testcontainers (Postgres), Spring Security Test, WireMock (AI providers, added in milestone 4), ArchUnit, JaCoCo
- Frontend: Vitest 5, React Testing Library, MSW 3 (note: option is `onUnhandledFrame`, not `onUnhandledRequest`), oxlint
- E2E: Playwright (`e2e/`), smoke test in `e2e/tests/smoke.spec.ts`
- Security: OWASP Dependency-Check, tenant-isolation tests

## Repository layout
```
backend/     Spring Boot app, package-by-feature under com.salon:
             tenant, auth, staff, client, visit, media, ai/{recommendation,imagegen,jobs}, billing, common
             Flyway migrations in src/main/resources/db/migration
frontend/    React app: src/{pages,features/*,api,components}
infra/       docker-compose.yml (postgres :5433, seaweedfs S3 :8333, keycloak :8180 with realm in infra/keycloak/)
e2e/         Playwright tests
.github/     CI workflows
docs/progress/  Progress reports (YYYY-MM-DD.md), written by the progress-reporter subagent
.claude/agents/ Local-only subagents, git-ignored (progress-reporter, code-quality-reviewer, backend-builder)
```

## Commands
```bash
docker compose -f infra/docker-compose.yml up -d   # local Postgres, S3, Keycloak
cd backend && ./mvnw verify                        # build + all backend tests (Docker must be running for Testcontainers)
cd backend && ./mvnw test -Dtest='ApiInfoControllerTest,LayeringRulesTest'   # tests that don't need Docker
cd backend && ./mvnw spring-boot:run -Dspring-boot.run.profiles=local   # run API with local defaults
cd frontend && npm install && npm run dev          # run web app
cd frontend && npm test && npm run lint && npm run build
cd e2e && npx playwright test                      # end-to-end; needs backend on :8080 (starts frontend itself)
```

First login: a user with no `staff` row calls `POST /api/onboarding/salon {"name": "..."}` (needs a token with `email`; display name from `name`, else `preferred_username`). It creates the salon (plan `TRIAL`) and an `OWNER` staff row; 409 if the user already has a staff row. All other `/api/**` endpoints then work for them.

## Rules
- **Multi-tenancy:** the tenant is resolved from the database, not a token claim: `auth/TenantContextFilter` maps JWT `sub` → active `staff` row (`identity_subject`) → `TenantContext(salonId, staffId, role)`, adds authority `ROLE_<role>` and binds it with `TenantScope` (a JDK `ScopedValue`) for the request. Unknown or `active = false` staff get 403 (ProblemDetail) on every `/api/**` endpoint except `/api/onboarding/**`; revoking access = set `active = false`.
  - Every tenant-owned entity maps `salon_id` with Hibernate `@TenantId`; `tenant/TenantIdentifierResolver` (set via `hibernate.tenant_identifier_resolver`) supplies the bound salon, so reads (including `findById`) are restricted and inserts are stamped automatically. With no tenant bound it uses a nil UUID and matches nothing (fail closed).
  - Hibernate fixes a session's tenant when the transaction opens: bind `TenantScope.callAs(...)` *before* starting a transaction (async workers, onboarding). Do not use test-managed transactions in tenant-aware `@DataJpaTest`s (see `StaffRepositoryTest`).
  - Native SQL is **not** tenant-filtered: add `salon_id = :salonId` yourself, or keep it to deliberate cross-tenant lookups (only `StaffRepository.findActiveMembership`/`existsInAnySalon`). `salon` itself is not filtered; look it up only by the current tenant's id.
  - Services get the tenant from `CurrentTenant.require()`; never accept `salon_id` from request bodies or paths. Cross-tenant ids must return 404 (`NotFoundException`).
  - Entity ids are UUIDv7 assigned in Java (`common/AssignedIdEntity`, `common/UuidV7`).
- **Privacy:** never send client names, contact details or other PII to AI providers. A client must have `photoConsent = true` before their photo is used for AI. Support deleting a client's photos on request.
- **Schema:** all changes via Flyway migrations; never use `ddl-auto=update`; never edit a migration that has been applied (add a new `V<n>__*.sql`).
- **AI calls:** isolate behind service interfaces; request structured JSON output and validate it; apply timeouts, retries and per-salon quotas. Never call real AI APIs in automated tests — use WireMock.
- **Secrets:** API keys come from environment variables only (see `.env.example`); never commit `.env`.
- **Public endpoints:** only `/api/public/**`, `/actuator/health`, and API docs are unauthenticated (`auth/SecurityConfig`). Everything else needs a JWT whose `aud` includes `salon-api`. ERROR dispatches are permitted so public-URL errors keep their real status.
- **Config:** `application.yml` has no fallbacks for connection settings or the issuer (fail fast in prod); local defaults live in `application-local.yml` (profile `local`, also used by tests).
- **Architecture:** controllers → services → repositories (enforced by ArchUnit). DTOs at the API boundary, not entities.
- **Errors:** `common/ApiExceptionHandler` returns RFC 9457 `ProblemDetail` for everything (validation 400 with `errors[{field,message}]`, 403, 404 `NotFoundException`, 409 `ConflictException`/constraint races); Security's access-denied handler delegates to it. Throw these exceptions from services, not `ResponseStatusException`.
- **API contract:** keep the OpenAPI spec (springdoc) current; the frontend TS client is generated from it.

## Database conventions
Schema lives in `backend/src/main/resources/db/migration` (V1–V6: salon, staff, client, visit, photo, recommendation, recommended_style, generated_image). Rules, enforced by `schema/DatabaseSchemaTest`:
- **IDs:** `uuid` primary keys, default `uuid_v7()` (time-ordered, defined in V2; switch to built-in `uuidv7()` on PostgreSQL 18). Java code should also generate UUIDv7.
- **Tenancy:** every table except `salon` has `salon_id uuid NOT NULL` and `UNIQUE (salon_id, id)`; child tables reference parents with composite FKs `(salon_id, parent_id)`, so the database rejects cross-salon links.
- **Types:** `text` + `CHECK` length limits (not `varchar(n)`); enumerations as `text` + `CHECK (x IN (...))` (not PG enums); `timestamptz` for all times; `jsonb` only for free-form data (e.g. recommendation preferences).
- **Timestamps:** every table has `created_at`/`updated_at`; add a `BEFORE UPDATE ... EXECUTE FUNCTION set_updated_at()` trigger to new tables.
- **Indexes:** every FK must be covered by an index whose leading columns are the FK columns; lead list indexes with `salon_id`; use partial indexes for filtered lists (`archived_at IS NULL`) and queues (`status = 'QUEUED'`).
- **Deletes:** deleting a client cascades to visits, photos and all AI data (erasure/consent withdrawal); deleting staff uses `ON DELETE SET NULL (column)` so history and `salon_id` are kept.
- **Pagination:** keyset (cursor) pagination on lists — list indexes end with `id` as a tie-breaker, e.g. `WHERE (visited_at, id) < (:lastAt, :lastId) ORDER BY visited_at DESC, id DESC`. No large `OFFSET`s.
- **Timeouts:** every connection gets `statement_timeout=30s` and `idle_in_transaction_session_timeout=60s` (Hikari `data-source-properties.options`). A migration that may run longer must begin with `SET LOCAL statement_timeout = 0;`.
- **Monitoring:** local Postgres preloads `pg_stat_statements` (see `infra/docker-compose.yml`) for finding slow queries.
- **Queue:** `generated_image` is the image-generation work queue; claim jobs with `FOR UPDATE SKIP LOCKED` ordered by `run_after`.
- **Not yet:** Row-Level Security policies (defence in depth beneath the Hibernate `@TenantId` restriction).

## Testing expectations
- New endpoint ⇒ controller slice test + service unit test + tenant-isolation test.
- New repository query ⇒ `@DataJpaTest` with Testcontainers Postgres.
- New UI feature ⇒ component test with RTL + MSW; critical flows covered in Playwright.
- Keep JaCoCo coverage threshold passing in `./mvnw verify`.

## Delivery milestones
1. Foundation (scaffold, docker-compose, CI)
2. Multi-tenancy & auth
3. Clients & hairstyle history
4. AI recommendations (Claude)
5. Image generation previews
6. SaaS billing & quotas
7. Hardening & deploy
