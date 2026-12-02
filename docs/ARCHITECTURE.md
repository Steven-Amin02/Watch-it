# WatchIt Architecture & Refactoring Guide

## 1. Architectural Principles

The legacy codebase consisted of 18 flat `.java` files declaring `package Model;` directly inside the repository root, mixing console I/O (`9` competing `Scanner(System.in)` instances), CSV persistence, business rules, and domain models in the same classes.

The restructured project enforces **Clean Layered Architecture** with strict unidirectional dependencies:

```text
CLI Controllers  --->  Services  --->  Repository Interfaces  <---  JSON Repositories
     |                    |                                               |
     +--------------------+----------->  Domain Models & Validators  <----+
```

### Layer Responsibilities

1. **Domain Layer (`com.watchit.domain`)**
   - Pure Java entities (`Account`, `User`, `Admin`, `Movie`, `Series`, `Director`, `CastMember`, `Plan`, `Subscription`) and immutable records (`Language`, `WatchRecord`, `PaymentCard`, `PaymentTransaction`).
   - Zero knowledge of console I/O, files, JSON, or repositories.
   - All domain invariants enforced via `Validators`.

2. **Exception Hierarchy (`com.watchit.exception`)**
   - Unchecked domain runtime exceptions inheriting from `WatchItException` (`AuthenticationException`, `AuthorizationException`, `ValidationException`, `ResourceNotFoundException`, `DuplicateResourceException`, `SubscriptionException`, `PaymentException`, `StorageException`).
   - Prevents checked-exception leaks (`throws Exception`) across service contracts and gives CLI controllers clean, uniform error presentation.

3. **Security Layer (`com.watchit.security`)**
   - `PasswordHasher` interface implemented by `Pbkdf2PasswordHasher` (`PBKDF2WithHmacSHA256`, 65,536 iterations, random 16-byte salt per hash, `MessageDigest.isEqual` constant-time verification).

4. **Repository Layer (`com.watchit.repository`)**
   - Generic `Repository<T, ID>` and specialized entity interfaces (`UserRepository`, `AdminRepository`, `MovieRepository`, `SeriesRepository`, `PlanRepository`, `WatchRecordRepository`, `PaymentRepository`).
   - Implemented by `com.watchit.repository.json.*` using `JsonFileStore<T>` (Jackson + `JavaTimeModule`) with synchronized access and **atomic writes** (write `.tmp` file then atomic move).
   - Swapping JSON persistence for JDBC/SQLite/PostgreSQL only requires implementing the repository interfaces and updating `ApplicationContext`.

5. **Service Layer (`com.watchit.service`)**
   - Stateless business orchestrators receiving dependencies and `java.time.Clock` via constructors for deterministic testing:
     - `AuthService` — registration, authentication, profile updates, uniqueness checks
     - `MovieService` — shared catalog CRUD, recent releases
     - `SeriesService` — franchise/collection management
     - `DiscoveryService` — search, non-mutating sort, scored recommendations
     - `PaymentService` — Luhn/CVV/expiry card validation and masked receipt persistence
     - `SubscriptionService` — subscription lifecycle, status/expiration/quota notifications, admin-only plan management
     - `WatchService` — quota-enforced movie watching, dynamic user rating updates, To-Watch management
     - `AdminAnalyticsService` — per-user and platform-wide engagement & revenue analytics
     - `SeedDataService` — idempotent starter plans and demo catalog bootstrap

6. **Configuration & DI (`com.watchit.config`)**
   - `AppConfig` resolves runtime storage paths via system property, environment variable, or default `data/`.
   - `ApplicationContext` wires the entire object graph without static singletons.

7. **CLI Layer (`com.watchit.cli`)**
   - `ConsoleIO` owns the single `BufferedReader` / `PrintStream`, typed prompt validation, and table rendering.
   - `WatchItCli`, `UserMenuController`, `AdminMenuController`, and `SubscriptionMenuController` handle presentation only and delegate all work to services.

---

## 2. Key Legacy Defects Resolved

| Area | Legacy Issue | Senior Engineering Fix |
| :--- | :--- | :--- |
| **Build & Structure** | 18 flat files declaring `package Model;`, no build tool, no tests | Standard Gradle 9.6 Kotlin DSL layout (`src/main/java`, `src/test/java`), Java 21 release target, `-Xlint:all -Werror`, JUnit 5 |
| **Shared Catalog** | `Admin` kept a private `movielist` disconnected from `Main.movies` | Shared `MovieRepository` used across `MovieService`, `DiscoveryService`, `WatchService`, and `AdminMenuController` |
| **Static Quota Bug** | `Subscription.MoviesWatched` was `static`, shared globally by all users | Instance-scoped `Subscription.moviesWatchedThisCycle` persisted per `User` |
| **Unreachable Status Check** | `Subscription.checkSubscriptionStatus()` nested identical `if ("Non-plan")` checks, telling paying users they had no plan | Clean `SubscriptionStatusReport` using `LocalDate` + `Clock` with accurate active, expired, and 3-day warning states |
| **Date/Time Bugs** | `Date.equals()` millisecond expiration matching; `Director` used `dd-mm-yyyy` (`mm` = minutes!) | Replaced `java.util.Date`/`Calendar` with `java.time.LocalDate`, `LocalDateTime`, `YearMonth`, and `Clock` |
| **Inheritance Misuse** | `Recommendation extends Movie` | Replaced with stateless `DiscoveryService` |
| **Search & Sort Bugs** | `sort*Desc` loop `for(i=size; i<=0; i--)` never ran; `searchByLanguage` searched `genre`; `searchByName/Director/Genre` printed inside loops; missing `break` in `Search` switch | Pure functional stream queries & comparators returning immutable sorted/filtered lists |
| **Cast NPE** | `private String fullName = firstName.concat(lastName);` executed before constructor assignment | Computed `CastMember.getFullName()` safely on demand |
| **Movie Math & Ctor** | `setRevenue(revenue)` assigned field to itself (`0`); `calcProfitability()` returned `budget - revenue` | Fixed constructor assignment and `revenue - budget` formula |
| **Recommendations** | Recommended movies the user had already watched | Filters out watched movies and scores candidates by matching genre, director, and cast |
| **To-Watch Bug** | Menu option 8 read user input and discarded it, adding an empty `new Movie()` | Stores validated `movieIds` on `User` and persists in `users.json` |
| **Security & RBAC** | Plaintext passwords; login ignored entered ID; regular users could invoke `Plan.modifyPlan()`; CVV check return value ignored | Salted PBKDF2 hashing; unified credential verification; admin-only `updatePlan()` with `AuthorizationException`; strict Luhn + CVV + expiry validation; masked receipts |
| **Unwired Entities** | `Series`, `Language`, `Cast`, `Payment`, and `Admin.viewUserStats` were incomplete or unused | Fully wired into services, persistence, CLI menus, and analytics |
