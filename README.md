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

Start the app with the `dev` profile:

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
| Database | `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`. Each has a local default (`birdnest` database, user and password on `localhost:5432`). | The same variables, with no default. The app does not start without them. |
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
`dev` profile, with the local default password and `DEBUG` logs.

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
- Flyway logs `PostgreSQL 16 is newer than this version of Flyway`. This is a known warning. It
  does not stop the app.

## 6. Troubleshooting

| Symptom | Cause | Fix |
| --- | --- | --- |
| `Cannot connect to the Docker daemon` | Docker is not running. | `sudo systemctl start docker` |
| `permission denied ... /var/run/docker.sock` | Your user is not in the `docker` group. | See section 1. Start a new shell after the change. |
| `Bind for 0.0.0.0:5432 failed: port is already allocated` | Another database uses port 5432, for example the `birdnest-market-java21` database. | Stop the other database: `docker compose down` in that repo. |
| `Port 8080 was already in use` | Another app uses port 8080. | Stop the other app. |
| `invalid target release: 1.8` or Java 11 in `mvn -v` | `JAVA_HOME` points to the system JDK 11. | `export JAVA_HOME=$HOME/.jdks/jdk8u514-b01` |
| `JAVA_HOME is not set` from `scripts/run.sh` | `JAVA_HOME` is empty in this shell. | Export it, as in section 2. |
| `No jar found in target/` | The jar is not built. | `mvn -q package` |
| `prod` stops with `Failed to configure a DataSource` | A `DB_*` variable is missing. | Export `DB_URL`, `DB_USERNAME` and `DB_PASSWORD`. |
