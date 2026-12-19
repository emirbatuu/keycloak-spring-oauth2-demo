# Keycloak + Spring Boot OAuth 2.0 / OIDC Demo (Authtake Internship)

[![CI](https://github.com/emirbatuu/keycloak-spring-oauth2-demo/actions/workflows/ci.yml/badge.svg)](https://github.com/emirbatuu/keycloak-spring-oauth2-demo/actions/workflows/ci.yml)
![Java 25](https://img.shields.io/badge/Java-25-ED8B00)
![Spring Boot 4](https://img.shields.io/badge/Spring%20Boot-4.1-6DB33F)
![Keycloak](https://img.shields.io/badge/IAM-Keycloak%20OIDC-008AAA)

> **Türkçe dokümantasyon:** Detaylı Türkçe kurulum ve karşılaşılan sorunlar notları için [README.tr.md](./README.tr.md) dosyasına bakabilirsiniz.

A minimal **OAuth 2.0 / OpenID Connect (OIDC) Resource Server** built with **Java Spring Boot** and **Keycloak** (Docker Compose with persistent volume) during my **Authtake** software/security engineering internship. Validates Bearer JWT tokens issued by Keycloak and maps `realm_access.roles` claims into Spring Security `ROLE_*` authorities for endpoint-level RBAC.

---

## Architecture Flow

```mermaid
sequenceDiagram
    participant C as Client (curl / App)
    participant KC as Keycloak (:8080)<br/>Realm: authtake
    participant API as Spring Boot API (:8081)<br/>OAuth2 Resource Server

    C->>KC: POST /protocol/openid-connect/token
    KC-->>C: Signed JWT (realm_access.roles)
    C->>API: GET /admin (Authorization: Bearer JWT)
    API->>KC: Fetch JWKS / verify issuer signature
    API->>API: KeycloakRoleConverter maps roles -> ROLE_*
    API-->>C: 200 OK (hasRole("admin")) or 401/403
```

---

## Endpoints & Verified Access Matrix

| Endpoint | Access Rule | No Token | Authenticated (no `admin`) | `admin` Role |
| :--- | :--- | :---: | :---: | :---: |
| `GET /hello` | `authenticated()` | `401` | `200 OK` | `200 OK` |
| `GET /profile` | `authenticated()` (reads JWT `preferred_username`, `email`, `name`) | `401` | `200 OK` (JSON) | `200 OK` (JSON) |
| `GET /admin` | `hasRole("admin")` | `401` | `403 Forbidden` | `200 OK` |

---

## Key Engineering Details

- **`KeycloakRoleConverter.java`:** Converts Keycloak's nested `realm_access.roles` claim into Spring Security `SimpleGrantedAuthority("ROLE_" + role)` instances with null/type guards (covered by JUnit 5 tests in `KeycloakRoleConverterTest`).
- **`SecurityConfig.java`:** Configures stateless JWT resource server validation via `spring.security.oauth2.resourceserver.jwt.issuer-uri`.
- **`docker-compose.yml`:** Starts Keycloak locally on `127.0.0.1:8080` with a named persistent Docker volume (`keycloak_data`) so realm/client/user configs survive container restarts. *(Demo-only default credentials.)*

## Quick Start

```bash
# 1) Start Keycloak (create realm "authtake", client "authtake-demo-app", user & "admin" role)
docker compose up -d

# 2) Run Spring Boot Resource Server on :8081
./mvnw spring-boot:run

# 3) Run unit tests
./mvnw test -Dtest=KeycloakRoleConverterTest
```
