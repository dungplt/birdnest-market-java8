# birdnest-market-java8

Backend of Birdnest Market, a marketplace for swiftlet nest (yến) trade.
This repo is the Java 8 version. The same features run on Java 21 in `birdnest-market-java21`.

Stack: Java 8, Spring Boot 2.7.18, PostgreSQL 16, Flyway, Maven, Checkstyle, Testcontainers.

## 1. Prerequisites

You need these tools on Ubuntu or on WSL2 (Ubuntu):

| Tool | Version | Check |
| --- | --- | --- |
| Docker Engine and the Compose plugin | Docker 29 or later | `docker run --rm hello-world` and `docker compose version` |
| Temurin JDK | 8 (`jdk8u514-b01`) | `$HOME/.jdks/jdk8u514-b01/bin/java -version` |
| Maven | 3.9 | `mvn -v` |
| git | any recent version | `git --version` |

Notes:

- Your user must be in the `docker` group, so that Docker and the tests run without `sudo`.
  Run `sudo usermod -aG docker $USER`, then start a new shell (on WSL: `wsl --shutdown` from
  Windows, then open WSL again).
- The JDK can be in another folder. Then use your own path in place of
  `$HOME/.jdks/jdk8u514-b01` in each command below.

## 2. First run

```bash
git clone git@github.com:dungplt/birdnest-market-java8.git
cd birdnest-market-java8
export JAVA_HOME=$HOME/.jdks/jdk8u514-b01
```

Start the database (PostgreSQL 16 in Docker, port 5432):

```bash
docker compose up -d
```

Build the jar. This also runs Checkstyle and all tests, so Docker must be running:

```bash
mvn -q package
```

Create a file named `.env` in the folder above this repo (`../.env`). It holds your local values and
is not in Git. The app needs these three lines:

```properties
DB_URL=jdbc:postgresql://localhost:5432/birdnest
DB_USERNAME=birdnest
DB_PASSWORD=birdnest
```

Photo upload needs three more lines, with the values from the API Keys page of Cloudinary. Without
them the app starts, but `POST /api/seller/photo-uploads` answers 503 `LST-007`:

```properties
CLOUDINARY_CLOUD_NAME=<your cloud name>
CLOUDINARY_API_KEY=<your API key>
CLOUDINARY_API_SECRET=<your API secret>
```

In the Upload Presets page of Cloudinary, keep no unsigned preset, or set each one to disallow a
public ID. An unsigned preset lets anybody upload without our signature.

Start the app with the `dev` profile, from the repo folder:

```bash
scripts/run.sh dev
```

A longer step-by-step guide, with how to find `JAVA_HOME`, is in
[scripts/README.md](scripts/README.md).

Open <http://localhost:8080/actuator/health>. The page must show `"status":"UP"` and
`"db":{"status":"UP"...}`. Stop the app with `Ctrl+C`.

Stop the database when you are done:

```bash
docker compose down
```

`docker compose down` keeps the data in the volume `birdnest-pgdata`. To delete the data too, use
`docker compose down -v`.

## 3. Profiles

| | `dev` | `prod` |
| --- | --- | --- |
| When | Local work. The default when no profile is set. | A server. |
| Database | `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, from `../.env` or from environment variables. The app does not start without them. | The same names, from environment variables only. The app does not start without them. |
| Health details | Shown (`db` status and more) | Hidden. Only `status` is shown. |
| Log level of `com.birdnest.market` | `DEBUG` | `INFO` |

Run `prod` on a local machine against the Docker database:

```bash
export DB_URL=jdbc:postgresql://localhost:5432/birdnest
export DB_USERNAME=birdnest
export DB_PASSWORD=birdnest
scripts/run.sh prod
```

On a server, always start the app with `scripts/run.sh prod`. A plain `java -jar` starts the
`dev` profile, with the local default JWT secret and admin password, and `DEBUG` logs.

## 4. JVM settings

`scripts/run.sh <profile>` reads the JVM flags from `config/jvm/<profile>.options`, one flag on
each line. Lines that start with `#` are comments. The sizes are for a machine with 8 GB of RAM.

| | `dev` | `prod` |
| --- | --- | --- |
| Heap | 256 MB at start, 1 GB maximum | 2 GB, fixed |
| Metaspace maximum | 256 MB | 384 MB |
| Garbage collector | G1 | G1, pause target 200 ms |
| Other | Faster start (`TieredStopAtLevel=1`) | GC log in `logs/gc.log`, stop on out of memory |
| Out of memory | Heap dump in `logs/` | Heap dump in `logs/` |

Why these sizes:

- `dev`: the same machine also runs VS Code, the Java language server, PostgreSQL in Docker, and
  the Maven test JVMs. So the app heap stops at 1 GB.
- `prod`: the JVM uses about 3 GB (2 GB heap and about 1 GB for metaspace, threads and code).
  PostgreSQL uses 1 to 2 GB and the OS about 1 GB. This leaves 2 to 3 GB free.

To change a value, edit the options file. Then make sure that the JVM accepts the file. This
command prints the values that the JVM uses and stops at once:

```bash
mkdir -p logs
"$JAVA_HOME/bin/java" $(grep -v -E '^\s*(#|$)' config/jvm/dev.options) \
    -XX:+PrintFlagsFinal -version | grep -E ' (InitialHeapSize|MaxHeapSize|UseG1GC) '
```

An unknown flag makes the command fail with `Unrecognized VM option`.

`mvn spring-boot:run` and the Run and Debug buttons of an IDE do not read the options files.
They use the JVM defaults.

## 5. Tests and checks

```bash
mvn -q test
```

- The tests start their own PostgreSQL container with Testcontainers. Docker must run. You do not
  need `docker compose up`.
- The first run downloads the `postgres:16-alpine` image (about 110 MB).
- Checkstyle runs in the `validate` phase of each build. A style problem stops the build. The
  rules are in `config/checkstyle/checkstyle.xml`.
- The compiler runs with `-Xlint:all -Werror`. A compiler warning stops the build.
- JaCoCo writes a coverage report after each `mvn -q test`: open `target/site/jacoco/index.html`. It is a report only. It does not stop the build.
- Flyway logs `PostgreSQL 16 is newer than this version of Flyway`. This is a known warning. It
  does not stop the app.

## 6. Configuration

Each setting has an environment variable or a property. `dev` has a default for the JWT key and the
first admin. The database and Cloudinary values have no default in any profile. `prod` has none for
`JWT_SECRET` too, so the app does not start without it.

| Setting | Variable or property | `dev` default | `prod` |
| --- | --- | --- | --- |
| JWT signing key (HS256, 32 bytes or more) | `JWT_SECRET` | A fixed dev key | Required |
| First admin phone | `ADMIN_SEED_PHONE` | `+84900000001` | Optional. Set it with the password to create the first admin. |
| First admin password | `ADMIN_SEED_PASSWORD` | `Admin#12345` | Optional. Set it with the phone. |
| Access token life | `app.jwt.access-ttl` | `PT1H` (1 hour) | Same |
| Refresh token life | `app.jwt.refresh-ttl` | `P7D` (7 days) | Same |
| Reset code life | `app.reset-code.ttl` | `PT10M` | Same |
| Reset code wrong tries | `app.reset-code.max-attempts` | `5` | Same |
| BCrypt strength | `app.security.bcrypt-strength` | `10` | Same |
| Photo storage (Cloudinary) | `CLOUDINARY_CLOUD_NAME`, `CLOUDINARY_API_KEY`, `CLOUDINARY_API_SECRET` | None. Without them photo upload is not available. | Same |

- The seed runs at start. It creates the admin only when no `ADMIN` user exists.
- In `dev`, the reset code is written to the app log (`Reset code for <phone> is <code>`). In
  `prod`, no SMS provider exists yet, so forgot password does not send a code.
- Never use the dev key or the dev admin password on a server.

## 7. Accounts and login (CR-2)

Log in as the dev admin: `POST /api/auth/login` with `{"phone":"+84900000001","password":"Admin#12345"}`.
The response has an `accessToken` and a `refreshToken`. Send the access token as
`Authorization: Bearer <accessToken>`.

| Endpoint | Who | Purpose |
| --- | --- | --- |
| `POST /api/accounts/register` | Anyone | Create a `USER` account. Phone `0xxxxxxxxx` or `+84xxxxxxxxx`, stored as `+84...`. Password 8 to 72 characters. |
| `GET /api/accounts/me`, `PUT /api/accounts/me` | Logged in | Read or change the own profile. |
| `PUT /api/accounts/me/password` | Logged in | Change the own password. All refresh tokens are revoked. |
| `POST /api/seller-requests` | Logged in | Ask to become a seller. |
| `POST /api/auth/login` | Anyone | Get an access token and a refresh token. |
| `POST /api/auth/refresh` | Anyone | Get a new access token with a refresh token. |
| `POST /api/auth/logout` | Logged in | Revoke the given refresh token. |
| `POST /api/auth/forgot-password` | Anyone | Send a reset code. Always returns 204. |
| `POST /api/auth/reset-password` | Anyone | Set a new password with the code. All refresh tokens are revoked. |
| `POST /api/admin/users/{id}/lock`, `/unlock` | `ADMIN` | Lock or unlock an account. |
| `PUT /api/admin/users/{id}/role` | `ADMIN` | Change a role. |
| `POST /api/admin/users/{id}/seller/revoke` | `ADMIN` | Remove the seller flag. |
| `POST /api/admin/seller-requests/{id}/approve`, `/reject` | `ADMIN` | Decide a seller request. |
| `GET /actuator/health` | Anyone | Health check. |

Known limits in this version:

- An access token stays valid until it expires (at most 1 hour), also after a password reset,
  a lock, or a role change. A refresh token stops at once.
- There is no limit on login or forgot password tries, and no phone check at register.
  Both are in the plan as later work.

Errors have the form `{"code":"...","message":"...","details":[...]}`. The codes are in the enum
`ErrorCode` (`common` package):

| Group | Codes |
| --- | --- |
| `COM` common | `COM-001` validation, `COM-002` malformed request, `COM-003` server error |
| `AUTH` login | `AUTH-001` not logged in, `AUTH-002` role not allowed, `AUTH-003` wrong phone or password, `AUTH-004` account locked, `AUTH-005` bad refresh token, `AUTH-006` bad reset code |
| `ACC` account | `ACC-001` phone taken, `ACC-002` old password wrong, `ACC-003` user not found, `ACC-004` cannot change self |
| `SEL` seller | `SEL-001` request pending, `SEL-002` already seller, `SEL-003` request not found, `SEL-004` request not pending, `SEL-005` not a seller |

## 8. Troubleshooting

| Symptom | Cause | Fix |
| --- | --- | --- |
| `Cannot connect to the Docker daemon` | Docker is not running. | `sudo systemctl start docker` |
| `permission denied ... /var/run/docker.sock` | Your user is not in the `docker` group. | See section 1. Start a new shell after the change. |
| `Bind for 0.0.0.0:5432 failed: port is already allocated` | Another database uses port 5432, for example the `birdnest-market-java21` database. | Stop the other database: `docker compose down` in that repo. |
| `Port 8080 was already in use` | Another app uses port 8080. | Stop the other app. |
| `invalid target release: 1.8` or Java 11 in `mvn -v` | `JAVA_HOME` points to the system JDK 11. | `export JAVA_HOME=$HOME/.jdks/jdk8u514-b01` |
| `JAVA_HOME is not set` from `scripts/run.sh` | `JAVA_HOME` is empty in this shell. | Export it, as in section 2. |
| `No jar found in target/` | The jar is not built. | `mvn -q package` |
| `URL must start with 'jdbc'` | `DB_URL` is missing. | `dev`: add the three `DB_*` lines to the local settings file, as in section 2. `prod`: export the three `DB_*` variables. |
| Photo upload answers 503 `LST-007` | A `CLOUDINARY_*` value is missing. | Add the three `CLOUDINARY_*` lines, as in section 2, and start the app again. |
