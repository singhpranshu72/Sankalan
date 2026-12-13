# Sankalan

Practice curated multiple-choice questions and real-world coding challenges across Data Structures, Algorithms,
OS, DBMS, and core programming languages.

An online exam & coding portal built with Spring Boot + MySQL:

- **Sign in / sign up** for **Students** and **Admins** (separate tabs; admin signup needs a secret key)
- **Home**: a practice IDE to write, compile and run your own code
- **MCQ**: subjects shown as cards. Admins build question banks; students take timed tests and get
  instant scores with an answer review and explanations
- **Coding**: topics with problems. Admins add problems with sample and hidden test cases; students solve them in
  the editor, run with custom input, and submit to be judged against every test case

| Language   | Toolchain                                                     |
|------------|---------------------------------------------------------------|
| Java       | OpenJDK `javac`, embedded through the `javax.tools` API (in-process) |
| C / C++    | GCC / G++                                                     |
| Python     | CPython                                                       |
| JavaScript | Node.js                                                       |

## Run

Requirements: JDK 21+, Maven, MySQL on `localhost:3306`, and whichever of gcc/g++, Python and Node.js you want
to support (languages whose toolchain isn't found are shown as "not installed").

1. Create your local secrets file (it is git-ignored):
   ```
   copy application-local.example.properties application-local.properties
   ```
   and set your MySQL password and an admin registration key in it.
   Alternatively use the environment variables `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` and `ADMIN_SIGNUP_KEY`.
2. Start the app:
   ```
   mvn spring-boot:run
   ```
3. Open http://localhost:8080 and sign up.

The `sankalan` database and its tables are created automatically, and an empty database is seeded with sample
subjects, questions and problems.

**Admin accounts:** choose the *Admin* tab on the sign-up page and enter the admin registration key
(`playground.admin-signup-key`). If no key is configured, admin sign-up is disabled.

## Tests

```
mvn test
```
Tests use a separate `sankalan_test` database that is recreated each run.

## Project structure (`src/main/java/com/playground`)

| Package | Contents |
|---------|----------|
| `controller` | REST controllers (HTTP only, no business logic) + `ApiExceptionHandler` |
| `service` | Business logic: `AuthService`, `SubjectService`, `McqService`, `CodingService`, `JudgeService`, `CodeExecutionService` |
| `repository` | Spring Data JPA repositories |
| `model` | JPA entities and enums (`User`, `Subject`, `McqQuestion`, `CodingProblem`, `TestCase`, ...) |
| `dto` | Request/response records, grouped by feature: `auth`, `subject`, `mcq`, `coding`, `execution` |
| `exception` | `NotFoundException` (404), `UnauthorizedException` (401), `ForbiddenException` (403), `TooBusyException` (429) |
| `security` | Spring Security config, user principal, user-details service |
| `config` | `PlaygroundProperties` (`application.properties` settings) and `DataSeeder` |
| `runner` | One compiler/interpreter integration per language |
| `executor` | `ProcessExecutor`: runs a process with timeout, stdin and output limits |

Request flow: `controller` → `service` → `repository` → `model`; controllers take and return `dto` types only.

## Pages

| Page | Purpose |
|------|---------|
| `login.html`, `signup.html` | Auth with Student/Admin tabs |
| `index.html` | Practice IDE (home) |
| `subjects.html?type=mcq\|coding` | Subject/topic cards; admins create/edit/delete |
| `mcq-subject.html?id=` | Test details and attempt history; admins manage the question bank |
| `mcq-test.html?id=` | Timed test with question palette, mark-for-review, auto-submit, result review |
| `coding-topic.html?id=` | Problem list with solved status; admins add/edit problems and test cases |
| `coding-problem.html?id=` | Statement and samples, editor, Run (custom input), Submit (judged), submission history |

## API overview

- Auth: `POST /api/auth/signup`, `POST /api/auth/login`, `POST /api/auth/logout`, `GET /api/auth/me`
- IDE: `GET /api/languages`, `POST /api/execute`
- Subjects: `GET /api/subjects?type=MCQ|CODING`, `GET /api/subjects/{id}`
- MCQ: `GET /api/mcq/subjects/{id}/test` (no answers), `POST /api/mcq/subjects/{id}/submit`, `GET .../attempts`
- Coding: `GET /api/coding/subjects/{id}/problems`, `GET /api/coding/problems/{id}` (samples only),
  `POST /api/coding/problems/{id}/submit`, `GET .../submissions`
- Admin only (`/api/admin/**`): subject CRUD, question CRUD, problem CRUD with test cases

Security: session cookies, BCrypt password hashes, CSRF protection (`XSRF-TOKEN` cookie → `X-XSRF-TOKEN` header),
and role checks on `/api/admin/**`. Answers and hidden test cases are never sent to students.

## Adding a language

Create a `@Component` that extends `AbstractProcessRunner` (see `PythonRunner` / `CRunner`). It gets picked up automatically.

## Security note on code execution

Each program runs in its own temp directory as a separate process, with a time limit and capped output.
The process is **not sandboxed**, so it can still read files, use the network, etc. as the server user.
Before exposing this publicly, run it inside a container or VM (e.g. Docker with `--network none`, memory/CPU limits, a non-root user).
