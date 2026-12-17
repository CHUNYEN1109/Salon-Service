# Salon Service

Multi-salon SaaS web app for hairdressers to:
1. Track each client's hairstyle history (visits, photos, cut/colour formulas, products, notes).
2. Get AI hairstyle recommendations from a client photo + history (Claude), with a generated preview image of the client wearing each suggested style (pluggable image-edit provider).

Status: greenfield — only this file exists so far. Sections below describe the planned setup.

## Tech stack
- **Backend:** Java 21, Spring Boot 3.x (Web, Security, Data JPA, Validation), Maven, Flyway
- **Database:** PostgreSQL 16
- **Storage:** S3-compatible (AWS S3 in prod, MinIO locally) via presigned URLs
- **Auth:** Spring Security + OAuth2/OIDC (Keycloak locally); JWT carries `tenantId` (salon) + role
- **Frontend:** React + TypeScript + Vite, TanStack Query, React Router, Tailwind + shadcn/ui
- **AI:** Anthropic Java SDK, default model `claude-sonnet-5-5` (vision + structured JSON output); image generation behind `ImageGenerationProvider` interface (Claude does not generate images)
- **Async:** Spring `@Async` + DB job table for image generation
- **Billing:** Stripe subscriptions + AI usage quotas
- **Infra/CI:** Docker, docker-compose, GitHub Actions, AWS (ECS/RDS/S3/CloudFront)

## Testing stack
- Backend: JUnit 5, Mockito, AssertJ, `@WebMvcTest`, `@DataJpaTest`, Testcontainers (Postgres, MinIO), Spring Security Test, WireMock (AI providers), ArchUnit, JaCoCo
- Frontend: Vitest, React Testing Library, MSW, ESLint/Prettier
- E2E: Playwright (`e2e/`)
- Security: OWASP Dependency-Check, tenant-isolation tests

## Repository layout
```
backend/     Spring Boot app, package-by-feature under com.salon:
             tenant, auth, staff, client, visit, media, ai/{recommendation,imagegen,jobs}, billing, common
             Flyway migrations in src/main/resources/db/migration
frontend/    React app: src/{pages,features/*,api,components}
infra/       docker-compose.yml (postgres, minio, keycloak)
e2e/         Playwright tests
.github/     CI workflows
```

## Commands
```bash
docker compose -f infra/docker-compose.yml up -d   # local Postgres, MinIO, Keycloak
cd backend && ./mvnw verify                        # build + all backend tests
cd backend && ./mvnw spring-boot:run               # run API
cd frontend && npm install && npm run dev          # run web app
cd frontend && npm test && npm run lint && npm run build
cd e2e && npx playwright test                      # end-to-end (AI stubbed)
```

## Rules
- **Multi-tenancy:** every tenant-owned entity has `salon_id` (indexed) and is covered by the Hibernate tenant filter set from the JWT. Never query tenant data without it. Cross-tenant access must return 404.
- **Privacy:** never send client names, contact details or other PII to AI providers. A client must have `photoConsent = true` before their photo is used for AI. Support deleting a client's photos on request.
- **Schema:** all changes via Flyway migrations; never use `ddl-auto=update`.
- **AI calls:** isolate behind service interfaces; request structured JSON output and validate it; apply timeouts, retries and per-salon quotas. Never call real AI APIs in automated tests — use WireMock.
- **Secrets:** API keys come from environment variables only; never commit them.
- **Architecture:** controllers → services → repositories (enforced by ArchUnit). DTOs at the API boundary, not entities.
- **API contract:** keep the OpenAPI spec (springdoc) current; the frontend TS client is generated from it.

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
