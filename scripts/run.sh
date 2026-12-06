#!/usr/bin/env bash
# Starts the app with the JVM options of one profile (dev or prod).
set -euo pipefail

usage() {
  echo "Usage: scripts/run.sh dev|prod" >&2
  exit 2
}

if [ "$#" -ne 1 ]; then
  usage
fi

profile="$1"
case "$profile" in
  dev|prod) ;;
  *) usage ;;
esac

repo_root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$repo_root"

if [ -z "${JAVA_HOME:-}" ]; then
  echo "JAVA_HOME is not set. Set it to a JDK 8 folder, for example \$HOME/.jdks/jdk8u514-b01." >&2
  exit 1
fi

options_file="config/jvm/$profile.options"
if [ ! -f "$options_file" ]; then
  echo "Options file not found: $options_file" >&2
  exit 1
fi

shopt -s nullglob
jars=(target/birdnest-market-*.jar)
shopt -u nullglob
if [ "${#jars[@]}" -eq 0 ]; then
  echo "No jar found in target/. Run mvn -q package first." >&2
  exit 1
fi

jvm_opts=()
while IFS= read -r line || [ -n "$line" ]; do
  if [[ "$line" =~ ^[[:space:]]*(#|$) ]]; then
    continue
  fi
  jvm_opts+=("$line")
done < "$options_file"

mkdir -p logs
exec "$JAVA_HOME/bin/java" "${jvm_opts[@]}" -Dspring.profiles.active="$profile" -jar "${jars[0]}"
