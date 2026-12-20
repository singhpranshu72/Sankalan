# Running Judge0 for Sankalan

Sankalan sends all user code (the practice IDE, "Run" on problems and judged submissions) to a
[Judge0](https://github.com/judge0/judge0) server. Judge0 queues the submissions and runs each one in
an `isolate` sandbox with CPU, memory, process and file-size limits. To handle more users, you add Judge0 workers;
the Sankalan server only sends code and waits for the result.

```
Browser ──> Sankalan (Spring Boot) ──HTTP──> Judge0 API (:2358) ──> Redis queue ──> Judge0 workers (sandboxed)
                                                   └── PostgreSQL (submissions)
```

## 1. Host requirements

Judge0 runs **only on Linux**. It does not work on Windows, macOS or Docker Desktop, because its sandbox needs
cgroup v1. Use a Linux server or VM (Ubuntu 22.04 is the officially documented setup) with Docker and Docker
Compose installed.

On Ubuntu 22.04, switch to cgroup v1 once:

```bash
sudo nano /etc/default/grub
# add systemd.unified_cgroup_hierarchy=0 to GRUB_CMDLINE_LINUX, e.g.
# GRUB_CMDLINE_LINUX="systemd.unified_cgroup_hierarchy=0"
sudo update-grub
sudo reboot
```

## 2. Install Judge0 CE (v1.13.1)

```bash
wget https://github.com/judge0/judge0/releases/download/v1.13.1/judge0-v1.13.1.zip
unzip judge0-v1.13.1.zip
cd judge0-v1.13.1
```

Edit `judge0.conf` before the first start. Use a long random value for each secret, for example from `openssl rand -hex 32`.

| Setting | Value for Sankalan | Why |
|---------|--------------------|-----|
| `REDIS_PASSWORD` | random secret | required |
| `POSTGRES_PASSWORD` | random secret | required |
| `AUTHN_HEADER` | `X-Auth-Token` (default) | header Sankalan sends |
| `AUTHN_TOKEN` | random secret | only callers with this token can submit code. Put the same value in Sankalan's `JUDGE0_AUTH_TOKEN` |
| `MAX_QUEUE_SIZE` | e.g. `10000` | the default of 100 is too small for an exam; when the queue is full, Judge0 answers 503 and Sankalan shows "busy, retry" |
| `COUNT` | number of parallel workers per worker container (default: 2 × CPUs) | throughput |
| `ENABLE_BATCHED_SUBMISSIONS` | `true` (default) | Sankalan sends test cases in batches |
| `MAX_SUBMISSION_BATCH_SIZE` | `20` (default) | must be ≥ `playground.judge0.max-batch-size` |
| `MAX_CPU_TIME_LIMIT`, `MAX_WALL_TIME_LIMIT`, `MAX_MEMORY_LIMIT` | defaults 15 s, 20 s, 256000 KB | Sankalan's limits must not exceed these |

Start it:

```bash
docker-compose up -d db redis
sleep 10s
docker-compose up -d
sleep 5s
curl -H "X-Auth-Token: <AUTHN_TOKEN>" http://localhost:2358/languages
```

The interactive API docs are at `http://<server>:2358/docs`.

**Do not expose port 2358 to the internet.** Allow only the Sankalan server to reach it, using a firewall or
private network, and keep `AUTHN_TOKEN` set.

## 3. Point Sankalan at Judge0

Use environment variables:

```
JUDGE0_URL=http://<judge0-host>:2358
JUDGE0_AUTH_TOKEN=<same value as AUTHN_TOKEN>
```

or add the settings to `application-local.properties`:

```properties
playground.engine=judge0
playground.judge0.url=http://<judge0-host>:2358
playground.judge0.auth-token=<same value as AUTHN_TOKEN>
```

When Sankalan starts it logs the language mapping, for example
`Judge0 language java -> Java (OpenJDK 13.0.1) (id 62)`. If Judge0 can't be reached, it logs a warning,
the IDE marks the languages as unavailable, and runs return HTTP 503 with the reason. Sankalan checks again
every 15 seconds, so restarting Sankalan after Judge0 comes up is not needed.

Other settings (`application.properties`, under `playground.judge0.`):

| Setting | Default | Meaning |
|---------|---------|---------|
| `cpu-time-limit` | 5 | CPU seconds per run |
| `wall-time-limit` | 10 | total seconds per run |
| `memory-limit-kb` | 256000 | memory per run |
| `max-batch-size` | 20 | test cases per batch request |
| `result-timeout-seconds` | 120 | maximum wait for Judge0, queue time included |
| `max-in-flight` | 200 | requests one Sankalan server sends to Judge0 at once (more get HTTP 429) |
| `language-ids.<id>` | matched by name | pin a Judge0 language id, e.g. `language-ids.java=62` |

## 4. Scaling

- **More workers on the same machine:** raise `COUNT`, or run more worker containers with
  `docker-compose up -d --scale workers=3`.
- **More machines:** run extra worker containers on other Linux hosts, pointing them at the same Redis and
  PostgreSQL (`REDIS_HOST`, `POSTGRES_HOST` in `judge0.conf`).
- **Rough sizing:** slots needed ≈ submissions per second × average run time ÷ 0.7. For example, 1,000 students
  submitting once a minute with 1.5 s runs need about 36 parallel workers.
- **Sankalan itself** runs with virtual threads (`spring.threads.virtual.enabled=true`), so thousands of
  requests waiting on Judge0 don't use up server threads.

## 5. Differences from the local engine

- **Java:** Judge0 saves the code as `Main.java`, so the class with `main` must be called `Main`.
  Sankalan reports a clear error otherwise.
- **Language versions** are the ones in the Judge0 image: Judge0 CE 1.13.1 ships OpenJDK 13, GCC 9.2,
  Python 3.8 and Node.js 12. Newer syntax is rejected, for example Java records or text blocks, and Python
  `match` statements.
- **Compilation per test case:** each test case is a separate Judge0 submission, so the code is compiled once
  per test case. Judge0 handles this in parallel across workers.
- **Time limits** are CPU time (fair under load) plus a wall-clock cap, instead of wall-clock time only.

## 6. Development without Judge0 (Windows)

Run the compilers installed on your machine instead. There is no sandbox, so use this only for local development:

```properties
# application-local.properties
playground.engine=local
```

The automated tests always use the local engine. The Judge0 integration is tested against a fake Judge0
server (`Judge0ExecutionEngineTest`).
