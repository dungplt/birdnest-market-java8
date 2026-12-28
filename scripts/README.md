# scripts/run.sh: how to run the app on a local machine

`scripts/run.sh` starts the app with the JVM settings of one profile (`dev` or `prod`).
It needs a Java 8 JDK. It finds the JDK from the environment variable `JAVA_HOME`.

## 1. Find the JDK folder

`JAVA_HOME` is the folder that contains `bin/java`. It is not the `java` file itself.

Look in these places, in this order:

```bash
ls ~/.jdks
ls /usr/lib/jvm
```

On this project, the Java 8 JDK is in `~/.jdks/jdk8u514-b01`. Your machine can have another name
or another folder.

To find the folder of a `java` command that is already on your `PATH`:

```bash
readlink -f "$(command -v java)"
```

The output ends with `/bin/java`. Remove that end. What remains is the JDK folder. For example,
`/usr/lib/jvm/jdk-11.0.33+10/bin/java` gives `/usr/lib/jvm/jdk-11.0.33+10`.

Do not use the default `java` of this machine for this repo. On this machine it is JDK 11, and the
repo needs JDK 8.

No Java 8 JDK on your machine? Download Temurin 8 from <https://adoptium.net/temurin/releases/?version=8>.
Unpack it in `~/.jdks`.

## 2. Set `JAVA_HOME`

Set it in the terminal where you run the script:

```bash
export JAVA_HOME=$HOME/.jdks/jdk8u514-b01
```

Use the folder from step 1 if yours is different.

Check that it is correct. The second command must print a version that starts with `1.8.0`:

```bash
echo $JAVA_HOME
$JAVA_HOME/bin/java -version
```

Note the `$` in the first command. Without it, `echo` prints the plain word `JAVA_HOME`.

`export` works only in the terminal where you type it. A new terminal window starts without it.
Two ways to avoid typing it each time:

- Zed: the project file `.zed/settings.json` sets `JAVA_HOME` in the built-in terminal of Zed.
- Other terminals: add this line to the end of `~/.bashrc`, then open a new terminal:
  `alias java8='export JAVA_HOME=$HOME/.jdks/jdk8u514-b01'`. After that, type `java8` before you
  work in this repo.

Do not put `export JAVA_HOME=...` in `~/.bashrc` as a fixed line. The Java 21 repo needs a
different JDK.

## 3. Run the script, step by step

Run each command in the repo folder.

1. Go to the repo and set `JAVA_HOME` (step 2):

   ```bash
   cd ~/java-migration/birdnest-market-java8
   ```

2. Start the database. `--wait` returns only when PostgreSQL accepts connections:

   ```bash
   docker compose up -d --wait
   ```

3. Build the jar. This also runs Checkstyle and the tests, so Docker must run:

   ```bash
   mvn -q package
   ```

4. Start the app with the `dev` profile. It reads the database values from `../.env` (see section 2
   of the main README). The command stays in the foreground:

   ```bash
   scripts/run.sh dev
   ```

5. In a second terminal, check the health of the app. The answer must contain
   `"status":"UP"`:

   ```bash
   curl -s localhost:8080/actuator/health
   ```

6. Stop the app with `Ctrl+C`. Then stop the database:

   ```bash
   docker compose down
   ```

## 4. The `prod` profile

`prod` has no default for the database. Set these three variables first:

```bash
export DB_URL=jdbc:postgresql://localhost:5432/birdnest
export DB_USERNAME=birdnest
export DB_PASSWORD=birdnest
scripts/run.sh prod
```

## 5. If the script stops

| Message | Cause | Fix |
| --- | --- | --- |
| `Usage: scripts/run.sh dev\|prod` | The profile is missing or wrong. | Type `dev` or `prod` after the script name. |
| `JAVA_HOME is not set` | `JAVA_HOME` is empty in this terminal. | Do step 2. |
| `No jar found in target/` | The jar is not built. | `mvn -q package` |
| `Options file not found` | You run an old copy of the repo. | Pull the latest code. |
| `Connection to localhost:5432 refused` | The database is not running. | `docker compose up -d --wait` |
| `Port 8080 was already in use` | Another app uses port 8080. | Stop that app. |
| `Unrecognized VM option` (seen with `prod`) | `JAVA_HOME` points to a newer JDK. The `prod` file has Java 8 GC log flags. | Use JDK 8 for this repo (step 1). |
