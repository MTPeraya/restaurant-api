# Restaurant API & Frontend

A secured Spring Boot REST API and React (Vite) frontend implementing authentication, role-based access control (RBAC), input validation, centralized error handling, audit logging, pagination, column-level database encryption, HTTPS cookie-based JWT sessions, and Google OAuth 2.0 login.

## Features Implemented

- **REST API & JPA (Lab 1 & 2)**: CRUD endpoints for restaurants using `UUID` primary keys and DTOs (`RestaurantRequest`, `SignupRequest`, `LoginRequest`).
- **Authentication & Security (Lab 2 & 8)**:
  - Password hashing with `Argon2PasswordEncoder`.
  - Stateless JWT stored in an `HttpOnly`, `Secure`, `SameSite=Strict` cookie (`__Host-token`) over HTTPS (`port 8443`).
  - Token store invalidation on `/api/auth/logout` and user profile/role retrieval via `/api/auth/me` (`UserInfoResponse` with `username` and `role`).
- **Authorization & Profiles (Lab 3)**:
  - Spring profiles: `test` (H2 in-memory) and `dev` (PostgreSQL).
  - RBAC: `GET /api/restaurants/**` (`ROLE_USER`, `ROLE_ADMIN`), `POST`/`PUT`/`DELETE /api/restaurants/**` and `/admin/**` (`ROLE_ADMIN`).
- **Validation & Global Error Handling (Lab 4)**:
  - Jakarta Bean Validation on all request DTOs.
  - `GlobalExceptionHandler` (`@ControllerAdvice`) handling `MethodArgumentNotValidException`, `EntityNotFoundException`, `EntityExistsException` (including duplicate username signup), `BadCredentialsException`, and JWT exceptions delegated from `JwtCookieAuthFilter` via `HandlerExceptionResolver`.
- **Audit Logging (Lab 5)**:
  - `AuthenticationEventListener` logging successful logins with username, roles, and timestamp, plus failed login attempts (`incorrect PASSWORD` vs `incorrect USERNAME`).
  - Google OAuth logins logged with username and role.
  - File logging to `log/restaurant-api.log` (git-ignored).
- **Pagination (Lab 6)**:
  - Paginated and sorted `GET /api/restaurants` (`offset`, `pageSize`, `sortBy`) serialized via `VIA_DTO` (`JacksonConfig`).
- **Database Column-Level Encryption (Lab 7)**:
  - AES encryption/decryption of `User.name` via `AttributeEncryptor` (`@Convert`).
- **React Frontend & Google OAuth (Lab 8 & 9)**:
  - Vite + React frontend in `restaurant-frontend/` running over HTTPS (`https://localhost:3001`) with `Login`, `Register`, `Restaurant` (role-aware admin menu & logout), `RestaurantAdd`, and `GoogleLoginButton` (`/api/auth/google`).

---

## Prerequisites

- **Java 25+** (or compatible JDK) & Maven Wrapper (`./mvnw`)
- **Node.js 18+** & `npm`
- **mkcert** (recommended for locally-trusted HTTPS certificates in the browser) or `keytool`

---

## Setup & Configuration

### 1. Backend Environment Variables

Copy `src/main/resources/.env.example` to `src/main/resources/.env` and fill in your secrets:

```bash
cp src/main/resources/.env.example src/main/resources/.env
```

Required variables:
- `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`
- `JWT_SECRET` (at least 256 bits)
- `DB_SECRET` (16 or 32 characters for AES column encryption)
- `GOOGLE_CLIENT_ID` (from Google Cloud Console)

### 2. Backend HTTPS Keystore (`keystore.p12`)

Spring Boot runs on `https://localhost:8443` and expects `src/main/resources/keystore.p12` with password `changeit` (git-ignored).

Using `mkcert` (recommended for browser testing):
```bash
mkcert -install
mkcert -pkcs12 localhost
mv localhost.p12 src/main/resources/keystore.p12
```

Or using `keytool`:
```bash
keytool -genkeypair -alias localhost -keyalg RSA -keysize 2048 \
  -storetype PKCS12 -keystore src/main/resources/keystore.p12 \
  -validity 365 -storepass changeit \
  -dname "CN=localhost" -ext "SAN=dns:localhost,ip:127.0.0.1"
```

### 3. Frontend Environment Variables

Copy `restaurant-frontend/.env.example` to `restaurant-frontend/.env` and set your Google Client ID:

```bash
cp restaurant-frontend/.env.example restaurant-frontend/.env
```

---

## Running the Application

### Backend (`https://localhost:8443`)

```bash
./mvnw spring-boot:run
```

> By default `application.properties` uses `spring.profiles.active=test` (H2). Switch to `dev` for PostgreSQL.

### Frontend (`https://localhost:3001`)

```bash
cd restaurant-frontend
npm install
npm run dev
```

---

## Running Tests & Build

```bash
# Backend integration & context tests
./mvnw test

# Frontend production build
cd restaurant-frontend && npm run build
```

---

## API Endpoints

| Method | Endpoint | Access | Description |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/auth/signup` | Public | Register a new user (`ROLE_USER`) |
| `POST` | `/api/auth/login` | Public | Authenticate and set `__Host-token` cookie |
| `POST` | `/api/auth/google` | Public | Verify Google ID token and set `__Host-token` cookie |
| `GET` | `/api/auth/me` | Authenticated | Return current `username` and `role` |
| `POST` | `/api/auth/logout` | Authenticated | Invalidate token and clear `__Host-token` cookie |
| `GET` | `/api/restaurants` | `ROLE_USER`, `ROLE_ADMIN` | Get paginated restaurants (`offset`, `pageSize`, `sortBy`) |
| `GET` | `/api/restaurants/{id}` | `ROLE_USER`, `ROLE_ADMIN` | Get restaurant by UUID |
| `GET` | `/api/restaurants/name/{name}` | `ROLE_USER`, `ROLE_ADMIN` | Get restaurant by name |
| `GET` | `/api/restaurants/location/{location}` | `ROLE_USER`, `ROLE_ADMIN` | Get restaurants by location |
| `POST` | `/api/restaurants` | `ROLE_ADMIN` | Create a restaurant |
| `PUT` | `/api/restaurants` | `ROLE_ADMIN` | Update a restaurant |
| `DELETE` | `/api/restaurants/{id}` | `ROLE_ADMIN` | Delete a restaurant by UUID |


---
## Notes 📝
> For running Google OAuth and PostgreSQL in `dev` profile locally, ensure real credentials (`GOOGLE_CLIENT_ID`, `VITE_GOOGLE_CLIENT_ID`, and PostgreSQL connection values) are populated in your local `.env` files (placeholders are documented in `.env.example` and `restaurant-frontend/.env.example`).