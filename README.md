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

Code runs on a [Judge0](https://github.com/judge0/judge0) server, which runs every program in a sandbox with CPU,
memory and process limits and scales out with more workers. See [judge0/README.md](judge0/README.md) to deploy it.
For development without Judge0, `playground.engine=local` runs the compilers installed on this machine instead:

| Language   | Judge0 (default engine)        | Local engine (`playground.engine=local`)                     |
|------------|--------------------------------|--------------------------------------------------------------|
| Java       | OpenJDK 13 (class must be `Main`) | OpenJDK `javac` through `javax.tools` (in-process)        |
| C / C++    | GCC 9.2                        | GCC / G++                                                    |
| Python     | Python 3.8                     | CPython                                                      |
| JavaScript | Node.js 12                     | Node.js                                                      |

## Run

Requirements: JDK 21+, Maven, MySQL on `localhost:3306`, and a reachable Judge0 server. With the local engine,
install whichever of gcc/g++, Python and Node.js you want to support instead.

1. Create your local secrets file (it is git-ignored):
   ```
   copy application-local.example.properties application-local.properties
   ```
   and set your MySQL password, an admin registration key, and the Judge0 URL and token in it.
   Alternatively use the environment variables `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `ADMIN_SIGNUP_KEY`,
   `JUDGE0_URL`, `JUDGE0_AUTH_TOKEN` and `EXECUTION_ENGINE` (`judge0` or `local`).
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
| `exception` | `NotFoundException` (404), `UnauthorizedException` (401), `ForbiddenException` (403), `TooBusyException` (429), `EngineUnavailableException` (503) |
| `security` | Spring Security config, user principal, user-details service |
| `config` | `PlaygroundProperties` (`application.properties` settings) and `DataSeeder` |
| `engine` | `ExecutionEngine` and its two implementations: `judge0.Judge0ExecutionEngine` (default; `Judge0Client` talks to the Judge0 API) and `LocalExecutionEngine` |
| `runner` | One class per language: name, editor mode, starter template, and how the local engine compiles and runs it |
| `executor` | `ProcessExecutor` (local engine): runs a process with timeout, stdin and output limits |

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

Create a `@Component` that extends `AbstractProcessRunner` (see `PythonRunner` / `CRunner`); it is picked up
automatically. For Judge0, add a pattern for its Judge0 language name to `LANGUAGE_NAMES` in
`Judge0ExecutionEngine`, or set `playground.judge0.language-ids.<id>=<judge0 id>`.

## Security note on code execution

With the default Judge0 engine, every program runs in Judge0's `isolate` sandbox on the Judge0 server, with CPU-time,
wall-time, memory, process and file-size limits, and network access off by default. Keep the Judge0 API private and
protected with `AUTHN_TOKEN` (see [judge0/README.md](judge0/README.md)).

The local engine (`playground.engine=local`) is **not sandboxed**: programs run as normal processes with the server
user's file and network access. Use it only for development and tests.
