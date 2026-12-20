# STR-001-001 — Code findings

- Story: docs/stories/STR-001-001-cms-stub-behavior.md
- Analyzed: 2026-12-20
- Analysis: inline (codebase-analyst agent not registered as a subagent type in this session; the same read-only analysis ran inline)
- Project root: wc_bank_cms (workspace: AI_Native_Actual_Exam; requirements home: docs/requirements/ at the workspace root)

## How it works today

`wc_bank_cms` is an untouched Spring Initializr skeleton. Spring Boot 4.2.1, Java 25, Maven wrapper (`pom.xml:7-8`, `pom.xml:30`). Dependencies: `spring-boot-starter-data-mongodb` (`pom.xml:35`), `spring-boot-starter-webmvc` (`pom.xml:39`), test starters `spring-boot-starter-data-mongodb-test` (`pom.xml:44`) and `spring-boot-starter-webmvc-test` (`pom.xml:49`). No validation starter, no Lombok, no HTTP client, no Testcontainers/embedded MongoDB.

Every card-related class is an empty placeholder:

- `src/main/java/com/example/old/wc_bank_cms/controller/CardsController.java:7-12` — `@RestController` + `@RequestMapping("cards")`, no handler methods.
- `src/main/java/com/example/old/wc_bank_cms/entity/Card.java:6-12` — empty `@Document` class; imports `@Id` (unused) and `tools.jackson.databind.annotation.JsonPOJOBuilder` (misplaced on the entity, used as a class annotation at line 9). No fields, no collection name. Default collection name for `Card` would therefore be Spring Data's derived `card`.
- `src/main/java/com/example/old/wc_bank_cms/AppConfig.java:15-18` — a `MongoClient` bean created from `mongodb://localhost:27017/local`. Because a `MongoClient` bean exists, Boot's `MongoAutoConfiguration` backs off and this client is used.
- `src/main/java/com/example/old/wc_bank_cms/AppConfig.java:21-33` — a `WebMvcConfigurer` CORS mapping for `/cards/**` from `http://localhost:8089` allowing `GET`, `POST`, `DELETE` only (line 30) — `PUT` is missing, so the planned `PUT /cards/{ref}/controls` would fail browser preflight from that origin.
- `src/main/java/com/example/old/wc_bank_cms/WcBankCmsApplication.java:6-13` — standard `@SpringBootApplication` at package `com.example.old.wc_bank_cms`.
- `src/main/resources/application.properties:1` — only `spring.application.name=wc_bank_cms`.
- `src/test/java/com/example/old/wc_bank_cms/WcBankCmsApplicationTests.java:6-12` — the only test: `@SpringBootTest` `contextLoads()`.

Spring Boot 4.2.1 MongoDB wiring facts (verified in the cached dependency sources):

- `org.springframework.boot.mongodb.autoconfigure.MongoProperties` is bound to `@ConfigurationProperties("spring.mongodb")` (spring-boot-mongodb-4.2.1-sources, `MongoProperties.java:32`) — not the Boot 3 `spring.data.mongodb` namespace used by `MongoProperties`.
- `MongoDatabaseFactoryConfiguration.mongoDatabaseFactory(...)` (spring-boot-data-mongodb-4.2.1-sources) takes the database from `spring.mongodb.database` first, otherwise from `MongoConnectionDetails.getConnectionString().getDatabase()`. With no `spring.mongodb.uri` set, `PropertiesMongoConnectionDetails` builds `mongodb://localhost/test`, so the `MongoDatabaseFactory` and `MongoTemplate` today target database **`test`** — the `/local` segment in `AppConfig.java:17` does not choose the database for Spring Data.
- Boot 4.2 test annotations used below live in `org.springframework.boot.webmvc.test.autoconfigure.*` (e.g. `AutoConfigureMockMvc`, verified in spring-boot-webmvc-test-4.2.1.jar) and `org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient` (spring-boot-resttestclient-4.2.1.jar). JUnit Jupiter, AssertJ, Awaitility, Mockito and the JDK `java.net.http.HttpClient` are all available without new dependencies.

Environment and baseline:

- MongoDB Community runs in Docker at `localhost:27017` (container `mongodb`, image `mongodb/mongodb-community-server:latest`, port `0.0.0.0:27017->27017`). The baseline `contextLoads` test connected to it (`Monitor thread successfully connected ... localhost:27017, type=STANDALONE` in the Maven output).
- `mongod`, `mongosh` and `mvn` are not on the host PATH; the Maven wrapper dist (3.10.2) is cached under `~/.m2/wrapper/dists` and `./mvnw -o` works offline. `mongosh` is only reachable through the Docker container (`docker exec -i mongodb mongosh ...`).
- Baseline command `./mvnw -o -B test` in `wc_bank_cms`: BUILD SUCCESS, 1 test (`WcBankCmsApplicationTests.contextLoads`), ~7 s total. Repository scan logged "Found 0 MongoDB repository interfaces".
- No `docs/plans` directory exists yet; no plan index (`docs/plans/index.md` or `README.md`) exists. `docs/contracts` does not exist; the story has no `## Contract` section and cites no contract artifact.
- Sibling project `wc.bank.backend` is an empty Spring Boot skeleton (`Application.java`, `ApplicationTests.java`, only `spring.application.name` in its properties). Out of scope, read only for boundary confirmation.

### Integration boundaries (whole-boundary view)

1. **Inbound HTTP / servlet boundary** — a servlet filter in front of `DispatcherServlet` (latency + timeout simulation applies to every request, including 404/400/409 responses and unknown paths), then `CardsController` handlers.
2. **JSON boundary** — Jackson 3 (`tools.jackson.databind`, evidenced by the `tools.jackson...JsonPOJOBuilder` import already in `Card.java:6`); DTO records, `BigDecimal` binding and scale, `HttpMessageNotReadableException` on malformed bodies → 400.
3. **Persistence boundary** — MongoDB via Spring Data repositories/MongoTemplate; collections `cards` (one document per card, `_id` = CMS reference) and `card_changes` (at most one change record per card, separate from the card document); database chosen by `spring.mongodb.database`; test database `wc_bank_cms_test`.
4. **Time boundary** — an injectable `java.time.Clock` for acceptance instant and effect evaluation; real wall-clock `Thread.sleep` in the filter for simulated latency (not the injected clock).
5. **Configuration boundary** — `spring.mongodb.database` and `cms.*` (`cms.change-effect-delay`, `cms.latency.min`, `cms.latency.max`), validated at startup.
6. **CORS boundary** — `AppConfig.java:28-30` (missing `PUT`).
7. **Consumer / contract boundary** — `wc.bank.backend` will call the stub later; no contract artifact exists. The response shape is fixed by the plan from REQ-CMS-001..013 and the confirmed wrapped-fields choice.
8. **Outbound boundary** — none: REQ-CMS-009 requires no real bank systems; the skeleton has only webmvc + mongodb starters (`pom.xml:35-39`) and no outbound clients.

## Conventions to follow

- Package-by-layer under `com.example.old.wc_bank_cms` with `controller` and `entity` subpackages and root-level `AppConfig` — seen in `src/main/java/com/example/old/wc_bank_cms/{controller,entity}` and `AppConfig.java`.
- Spring Web MVC annotations on controllers (`@RestController`, `@RequestMapping` class-level without a leading slash) — seen in `CardsController.java:7-8`.
- Spring Data MongoDB `@Document` entities with `org.springframework.data.annotation.Id` — seen in `Card.java:4-8`.
- No Lombok; plain Java classes with explicit members (Lombok is not a dependency, `pom.xml`).
- Starter-managed dependency versions, no explicit versions in `pom.xml` — seen in `pom.xml:32-52`.
- JUnit Jupiter tests via `@SpringBootTest` in `src/test/java/...` — seen in `WcBankCmsApplicationTests.java:6-12`.
- Maven wrapper at the project root (`./mvnw`, `./mvnw.cmd`), usable offline with `-o`; `.mvn/wrapper/maven-wrapper.properties` pins Maven 3.10.2 (`distributionType=only-script`).

## Touch points

| File | Symbol / area | Why it matters for this story |
| --- | --- | --- |
| `src/main/java/com/example/old/wc_bank_cms/entity/Card.java` | `Card` (empty `@Document`) | Becomes the card document: `@Document(collection = "cards")`, `@Id cmsRef`, app card ID, customer ID, `CardStatus`, three toggles, `BigDecimal perTransactionLimit`; remove misplaced `@JsonPOJOBuilder`. |
| `src/main/java/com/example/old/wc_bank_cms/entity/CardStatus.java` | new enum `LOCKED`, `UNLOCKED` | Card status values (REQ-CMS-007, AC16). |
| `src/main/java/com/example/old/wc_bank_cms/entity/CardChange.java` | new `@Document(collection = "card_changes")` | At-most-one pending/recent change per card: modified fields' submitted values, `acceptedAt`, `ChangeState` (PENDING, APPLIED); separate from the card record (REQ-CMS-013, AC28). |
| `src/main/java/com/example/old/wc_bank_cms/entity/ChangeState.java` | new enum `PENDING`, `APPLIED` | Reported change state stored on the change record. |
| `src/main/java/com/example/old/wc_bank_cms/repository/CardRepository.java` | new `MongoRepository<Card, String>` | Card lookup strictly by CMS reference (`findById`). |
| `src/main/java/com/example/old/wc_bank_cms/repository/CardChangeRepository.java` | new `MongoRepository<CardChange, String>` | Change-record lookup/save/delete by CMS reference. |
| `src/main/java/com/example/old/wc_bank_cms/config/CmsProperties.java` | new `@ConfigurationProperties("cms")` | Change-effect delay D (≤ 60 s) and latency bounds (defaults 1 s–2.5 s), validated at startup. |
| `src/main/java/com/example/old/wc_bank_cms/config/CmsConfig.java` | new `@Configuration` | Registers `CmsProperties` and the `Clock` bean used for acceptance/effect instants. |
| `src/main/java/com/example/old/wc_bank_cms/simulation/CmsCallSimulator.java` | new `@Component` | Global call counter (every 10th call times out), random latency picker, `reset()` for tests. |
| `src/main/java/com/example/old/wc_bank_cms/simulation/CmsCallSimulationFilter.java` | new `OncePerRequestFilter` | Sleeps simulated latency on every call; on a timeout call starts an async context with timeout 0 and returns without completing or invoking the handler. |
| `src/main/java/com/example/old/wc_bank_cms/dto/FieldState.java` | new enum `PENDING`, `APPLIED`, `NONE` | Per-field reporting marker. |
| `src/main/java/com/example/old/wc_bank_cms/dto/FieldView.java` | new record `(T value, FieldState state)` | Wrapped per-field JSON object. |
| `src/main/java/com/example/old/wc_bank_cms/dto/ControlsView.java` | new record | Wrapped `online`, `overseas`, `atm`, `perTransactionLimit`. |
| `src/main/java/com/example/old/wc_bank_cms/dto/CardResponse.java` | new record | `cmsRef`, `appCardId`, `customerId`, `status`, `controls` (AC25). |
| `src/main/java/com/example/old/wc_bank_cms/dto/ControlsChangeRequest.java` | new record | `PUT /cards/{ref}/controls` body: `online`, `overseas`, `atm`, `perTransactionLimit` (all required). |
| `src/main/java/com/example/old/wc_bank_cms/dto/ApiError.java` | new record `(String error)` | Error body for 400/404/409. |
| `src/main/java/com/example/old/wc_bank_cms/service/CardService.java` | new service | Read, submit, validate, conflict check, lazy effect application, response composition; synchronized for single-JVM consistency. |
| `src/main/java/com/example/old/wc_bank_cms/service/CardNotFoundException.java` | new exception | Unknown CMS reference → 404. |
| `src/main/java/com/example/old/wc_bank_cms/service/InvalidChangeException.java` | new exception | Invalid controls payload → 400. |
| `src/main/java/com/example/old/wc_bank_cms/service/ChangePendingException.java` | new exception | Change while another is pending → 409. |
| `src/main/java/com/example/old/wc_bank_cms/web/ApiExceptionHandler.java` | new `@RestControllerAdvice` | Maps the three exceptions and `HttpMessageNotReadableException` to status + `ApiError`. |
| `src/main/java/com/example/old/wc_bank_cms/controller/CardsController.java` | empty `@RestController` | Gets `GET /{ref}`, `POST /{ref}/lock`, `POST /{ref}/unlock`, `PUT /{ref}/controls`. |
| `src/main/java/com/example/old/wc_bank_cms/AppConfig.java` | `corsConfigurer` | Add `PUT` to `allowedMethods` (line 30). Keep the `MongoClient` bean as is. |
| `src/main/resources/application.properties` | config | Add `spring.mongodb.database=wc_bank_cms` and the `cms.*` defaults. |
| `scripts/seed-cards.js` | new mongosh script | Manual pre-population of `wc_bank_cms.cards` (no startup seeding, no provisioning endpoint). |
| `src/test/resources/application.properties` | new test config | `spring.mongodb.database=wc_bank_cms_test`. |
| `src/test/java/.../support/MutableClock.java`, `MutableClockConfig.java` | new test support | `@Primary` controllable `Clock` for deterministic PENDING→APPLIED tests. |
| `src/test/java/.../support/CmsTestData.java` | new test support | Fixture cards, wipe collections, reset simulator and clock. |
| `src/test/java/.../simulation/CallSimulationDefaultsTest.java`, `CallSimulationCadenceTest.java` | new tests | AC1–AC3. |
| `src/test/java/.../api/CardReadApiTest.java`, `NoStartupSeedingTest.java` | new tests | AC9–AC12, AC14, AC16, AC17, AC20–AC22, AC25–AC27. |
| `src/test/java/.../api/PendingChangeApiTest.java`, `ControlsValidationApiTest.java` | new tests | AC4–AC8, AC13, AC15, AC18, AC23, AC24, AC29, AC30. |
| `src/test/java/.../service/CardServiceTest.java`, `config/ChangeDelayConfigTest.java` | new tests | AC5, AC6, AC28, AC30, delay configuration. |

## Acceptance criteria status

All criteria are `not delivered`: the controller has no handler methods (`CardsController.java:7-12`), the entity has no fields (`Card.java:8-12`), and no filter, service, configuration or test beyond `contextLoads` exists (`application.properties:1`, `AppConfig.java:13-35`).

| AC | Status in the code today | Evidence | Proposed kind |
| --- | --- | --- | --- |
| AC1 | not delivered | No filter/interceptor or latency configuration exists — only MongoClient/CORS beans in `AppConfig.java:15-33`; no handler methods in `CardsController.java:7-12` | change |
| AC2 | not delivered | No request counter or simulation component anywhere in `src/main` | change |
| AC3 | not delivered | No timeout simulation; no servlet filter registered (`AppConfig.java:13-35`) | change |
| AC4 | not delivered | No handler methods (`CardsController.java:7-12`); `Card` has no fields (`Card.java:8-12`) | change |
| AC5 | not delivered | No delay configuration (`application.properties:1`); no change model (`Card.java:8-12`) | change |
| AC6 | not delivered | No change state or conflict handling; no service layer exists under `src/main/java/com/example/old/wc_bank_cms` | change |
| AC7 | not delivered | No response DTOs, status/controls fields, or change-state model (`Card.java:8-12`, `CardsController.java:7-12`) | change |
| AC8 | not delivered | Same as AC7 — no APPLIED reporting anywhere | change |
| AC9 | not delivered | No mapping accepts a card reference (`CardsController.java:7-12`); `Card` has no id field (`Card.java:8-12`) | change |
| AC10 | not delivered | No lookup logic exists; no distinction between CMS reference and app card ID in `Card.java:8-12` | change |
| AC11 | not delivered | No handler returns 404; no exception handler exists under `src/main` | change |
| AC12 | not delivered | No GET mapping (`CardsController.java:7-12`); `Card` has no status/controls fields (`Card.java:8-12`) | change |
| AC13 | not delivered | No update or read logic exists; `Card` empty (`Card.java:8-12`) | change |
| AC14 | not delivered | `Card` lacks status, online/overseas/atm toggles and limit (`Card.java:8-12`) | change |
| AC15 | not delivered | No update path exists (`CardsController.java:7-12`); `Card` has no fields (`Card.java:8-12`) | change |
| AC16 | not delivered | No status field or enum exists (`Card.java:8-12`) | change |
| AC17 | not delivered | No limit field exists (`Card.java:8-12`); no response returns controls | change |
| AC18 | not delivered | No PUT mapping or validation (`CardsController.java:7-12`); `pom.xml` has no validation starter either | change |
| AC19 | not delivered | Skeleton has no outbound client (`pom.xml:35-39`) but answers no calls (`CardsController.java:7-12`); no card data of its own exists yet | change |
| AC20 | not delivered | No repository or store access exists; baseline scan logged "Found 0 MongoDB repository interfaces"; `Card` empty (`Card.java:8-12`) | change |
| AC21 | not delivered | No mappings of any kind exist (`CardsController.java:7-12`) — no provisioning operation, but no card set is served either | change |
| AC22 | not delivered | `CardsController` matches `cards` but declares no GET handler (`CardsController.java:7-12`) | change |
| AC23 | not delivered | No POST lock/unlock handlers (`CardsController.java:7-12`) | change |
| AC24 | not delivered | No PUT controls handler (`CardsController.java:7-12`) | change |
| AC25 | not delivered | No response type carries CMS ref, app card ID or customer ID (`Card.java:8-12`) | change |
| AC26 | not delivered | `Card` has no customer ID field (`Card.java:8-12`) | change |
| AC27 | not delivered | No lookup logic or identifier distinction exists (`Card.java:8-12`) | change |
| AC28 | not delivered | No pending-change entity or collection exists (`Card.java:8-12`) | change |
| AC29 | not delivered | No change state or reporting exists (`CardsController.java:7-12`, `Card.java:8-12`) | change |
| AC30 | not delivered | No change state or reporting exists (`CardsController.java:7-12`, `Card.java:8-12`) | change |

## Build, run, and test commands

- `./mvnw -o -B test` — Maven wrapper (`.mvn/wrapper/maven-wrapper.properties`, distribution Maven 3.10.2 cached) run from `wc_bank_cms`; baseline result: BUILD SUCCESS, 1 test.
- `./mvnw -o -B -Dtest='<pattern>' test` — single-class/pattern runs during phases (Surefire from the Spring Boot parent).
- `./mvnw -o spring-boot:run` — runs the app (default port 8080, not configured otherwise; `application.properties:1`). Not needed for tests.
- Manual seed command (requires Docker container `mongodb`): `docker exec -i mongodb mongosh --quiet "mongodb://localhost:27017/wc_bank_cms" < scripts/seed-cards.js` — `mongosh` is not installed on the host.
- Tests: JUnit Jupiter with Spring Boot Test (`@SpringBootTest`, seen in `WcBankCmsApplicationTests.java:6`); test sources under `src/test/java/com/example/old/wc_bank_cms/`; no fixtures or test resources exist today. HTTP tests use `@SpringBootTest(webEnvironment = RANDOM_PORT)` with the JDK `java.net.http.HttpClient`; `spring-boot-starter-data-mongodb-test` and `spring-boot-starter-webmvc-test` are already dependencies (`pom.xml:44-49`).

## Risks and constraints

- **Boot 4 property namespace** — `MongoProperties` binds `spring.mongodb.*` (not `spring.data.mongodb.*`); using the old key would be silently ignored and the stub would use database `test`. Evidence: `MongoProperties.java:32` in spring-boot-mongodb-4.2.1-sources.
- **Misleading URI database** — `AppConfig.java:17` connects to `mongodb://localhost:27017/local`, but Spring Data's database comes from `spring.mongodb.database` / connection string, not the bean's URI path. Tests and prod must set the database property explicitly.
- **CORS lacks PUT** — `AppConfig.java:30` allows only GET, POST, DELETE for `/cards/**`; `PUT /cards/{ref}/controls` would be blocked for the configured browser origin.
- **Process-global timeout counter vs. cached test contexts** — the every-10th counter lives in a singleton bean, and Spring Test caches contexts across test classes; tests must reset it before each test, and HTTP tests must keep non-timeout tests under 10 calls per test or use the reset.
- **Held-open timeout requests** — an unanswered call keeps a server connection/async context alive until the client closes it; at 1 in 10 calls these accumulate on a long-lived stub. Acceptable for a stub; must use `AsyncContext.setTimeout(0)` so the container does not later emit an error response.
- **Upper latency bound headroom** — the default random latency range is [1 s, 2.5 s] so that processing/serialization keeps client-observed time within 3 s (AC1); a full 3 s sleep could exceed the ceiling.
- **Timing tests are real-time and slow** — the default-latency 10-call test takes roughly 25 s; the rest of the suite overrides latency to 10–20 ms.
- **MongoDB container required** — the test suite needs `localhost:27017` (Docker container `mongodb`) running; all tests share the database `wc_bank_cms_test` sequentially (Surefire default, no parallel execution configured).
- **BigDecimal scale semantics** — validation rejects `scale() > 2` on the submitted `BigDecimal` (so `10.123` and `10.500` are rejected, `0` and `125000.75` accepted); JSON number binding preserves scale in Jackson 3. Round-trip through MongoDB uses Decimal128-capable converters (`MongoConverters.*Decimal128*` in spring-data-mongodb 5.2.1) and the seed script uses `NumberDecimal`.
- **Single-JVM consistency** — service methods are synchronized in-process; the stub is not designed for multiple instances sharing one database.
- **No contract artifact** — the backend is an empty skeleton (`wc.bank.backend/.../Application.java`); the wrapped JSON response shape is a plan decision from REQ-CMS-011/012 and is recorded in `plan.md` §3.2, not in any contract file.

## Open questions from analysis

None. Resolved with the user on 2026-12-20: pending change held in a separate MongoDB collection with lazy effect evaluation against an injectable `Clock`; wrapped per-field JSON (`{value, state}`); tests against the real local MongoDB in a dedicated test database; `PUT` added to the existing CORS mapping as an enabling change.
