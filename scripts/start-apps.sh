#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"

# Prefer an explicit JAVA_HOME; otherwise try a common local Temurin 21 install.
if [[ -z "${JAVA_HOME:-}" ]]; then
  for candidate in \
    "$HOME/tools/jdk-21.0.13.1+2" \
    "$HOME/tools/jdk-21" \
    /usr/lib/jvm/java-21-openjdk-amd64
  do
    if [[ -x "$candidate/bin/javac" ]]; then
      export JAVA_HOME="$candidate"
      break
    fi
  done
fi

if [[ -n "${JAVA_HOME:-}" ]]; then
  export PATH="$JAVA_HOME/bin:$PATH"
fi

if ! command -v javac >/dev/null 2>&1; then
  echo "error: JDK 21 with javac is required (got a JRE-only Java, or none)." >&2
  echo "Set JAVA_HOME to a JDK 21 install, then re-run." >&2
  exit 1
fi

echo "Using Java: $(java -version 2>&1 | head -1)"
echo "Ensure Kafka is up: docker compose up -d"

mvn -q -DskipTests package

java -jar "$ROOT/poc-human-resources/target/poc-human-resources-0.1.0-SNAPSHOT.jar" &
java -jar "$ROOT/poc-project-management/target/poc-project-management-0.1.0-SNAPSHOT.jar" &
java -jar "$ROOT/poc-employee-leaves/target/poc-employee-leaves-0.1.0-SNAPSHOT.jar" &
java -jar "$ROOT/poc-employee-hub/target/poc-employee-hub-0.1.0-SNAPSHOT.jar" &

echo "Apps started (HR :8081, PM :8082, Leaves :8083, Hub :8080)."
echo "Use 'jobs' / kill to manage background JVMs in this shell."
