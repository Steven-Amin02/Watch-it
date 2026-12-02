# WatchIt — Java Streaming Platform CLI

A cleanly architected, layered Java console application for a movie & series streaming platform supporting user/admin authentication, movie & series catalog management, personalized recommendations, watch history & ratings, subscription tiers, and validated card checkout with JSON persistence.

---

## Architecture Overview

WatchIt follows a **Clean Layered Architecture** with strict separation of concerns, constructor-based manual dependency injection, and zero static mutable state:

```text
src/main/java/com/watchit/
├── WatchItApplication.java        # Thin entry point (composition root)
├── config/                        # AppConfig & ApplicationContext (manual DI)
├── domain/
│   ├── model/                     # Pure domain entities & immutable records
│   └── validation/                # Centralized domain invariants & Luhn/email/password rules
├── exception/                     # Typed runtime domain exception hierarchy
├── security/                      # PBKDF2-HMAC-SHA256 salted password hashing
├── repository/                    # Generic & entity Repository interfaces
│   └── json/                      # Thread-safe, atomic Jackson JSON file repositories
├── service/                       # Pure business logic (Auth, Movie, Series, Discovery, Watch, Subscription, Payment, Analytics, SeedData)
└── cli/                           # Centralized ConsoleIO & modular menu controllers
```

See [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) for the full architectural blueprint, dependency flow, and complete catalog of legacy bugs resolved during the restructure.

---

## Key Features

- **Role-Based Authentication & Security**
  - Users (`@watchit.com`) and Admins (`@watchit.admin.com`) with domain-validated registration.
  - Passwords hashed using **PBKDF2-HMAC-SHA256** (65,536 iterations, 16-byte `SecureRandom` salt, constant-time verification).
  - Account login via username or account ID.
- **Movie & Series Catalog**
  - Full movie metadata: director, cast members, languages, genres, IMDb score, dynamic average user ratings, budget, revenue, profitability (`revenue - budget`), views, and release date.
  - Full `Series` grouping & browsing for curated collections.
  - Admin CRUD operates directly on the shared catalog repository.
- **Discovery & Recommendations**
  - Case-insensitive search by **title, genre, director, actor/cast, or language**.
  - Non-mutating sorting by **user rating, IMDb score, views, release date, or title** (ASC / DESC).
  - Personalized recommendations scoring unwatched movies by preferred genre, director, and cast (excluding already-watched titles), with a popular fallback for new users.
- **Subscriptions, Payments & Watch Quotas**
  - Four tiers (`Non-plan`, `Basic`, `Standard`, `Premium`) persisted in `data/plans.json`.
  - Per-user monthly watch quota tracking, 30-day billing cycle expiration checks, 3-day renewal warnings, and low-quota reminders.
  - Integrated Visa & Mastercard checkout with **Luhn checksum**, 3-digit CVV, and expiry validation. Persisted receipts store **only masked card numbers** (`****-****-****-1234`)—raw PAN and CVV are never saved.
  - Role-based access control: only Admins can modify subscription plan pricing or quotas.
- **Analytics & Persistence**
  - Admin platform dashboard and per-user engagement stats (watch count, unique titles, average rating given, favorite genre, quota usage, total spend).
  - Atomic JSON file storage (`write temp -> atomic move`) under `data/` (configurable via `-Dwatchit.data.dir=...` or `WATCHIT_DATA_DIR`).

---

## Requirements

- **JDK 21+** (compiled with `--release 21`, tested on JDK 25 LTS)
- No global Gradle installation required—use the included Gradle Wrapper (`./gradlew` / `gradlew.bat`).

---

## Quick Start

### Run the Test Suite
```bash
# Windows PowerShell / CMD
.\gradlew.bat test

# macOS / Linux
./gradlew test
```

### Run the Application
```bash
# Windows PowerShell / CMD
.\gradlew.bat run --console=plain

# macOS / Linux
./gradlew run --console=plain
```

### Demo Accounts (Seeded Automatically on First Launch)
When the `data/` directory is empty, `SeedDataService` creates starter plans, 7 sample movies, 1 sample series, and two demo accounts:

| Role | Username | Account ID | Email | Password |
| :--- | :--- | :--- | :--- | :--- |
| **Admin** | `admin` | `A-10001` | `admin@watchit.admin.com` | `Admin@1234` |
| **User** | `alex` | `U-10001` | `alex@watchit.com` | `Watch@1234` |

> **Tip:** To use a custom data directory (e.g., for testing), set `-Dwatchit.data.dir=/path/to/dir` or the `WATCHIT_DATA_DIR` environment variable.

---

## Testing Strategy

The JUnit 5 suite under `src/test/java/com/watchit/` covers:
- Password hashing salting, verification, and tamper rejection (`Pbkdf2PasswordHasherTest`)
- Domain validation rules & Luhn credit card verification (`ValidatorsTest`, `MovieTest`)
- Atomic JSON repository round-trip persistence across restarts (`JsonRepositoriesTest`)
- Sign-up, login, duplicate checks, and profile updates (`AuthServiceTest`)
- Shared Movie & Series CRUD and deterministic date-window queries (`MovieAndSeriesServiceTest`)
- Search (all 5 criteria), immutable sorting, and unwatched recommendation scoring (`DiscoveryServiceTest`)
- Card validation, masked receipts, subscription lifecycle, expiration alerts, and admin RBAC (`SubscriptionAndPaymentServiceTest`)
- Per-user quota isolation, rating averaging, To-Watch cleanup, and Admin analytics (`WatchServiceTest`, `AdminAnalyticsServiceTest`)
