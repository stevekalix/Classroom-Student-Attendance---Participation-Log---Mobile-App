#!/usr/bin/env sh
set -eu
cd "$(dirname "$0")/.."
sh ./mvnw -q dependency:build-classpath -Dmdep.outputFile=target/database-classpath.txt -DincludeScope=runtime
database_classpath=$(cat target/database-classpath.txt)
if [ -n "${JAVA_HOME:-}" ]; then
  java_command="$JAVA_HOME/bin/java"
else
  java_command=java
fi
exec "$java_command" --class-path "$database_classpath" scripts/CheckDatabase.java
