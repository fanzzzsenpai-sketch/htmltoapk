#!/bin/sh
# Launcher Gradle. Jika gradle-wrapper.jar belum ada, jalankan sekali:
#   gradle wrapper --gradle-version 8.5
DIR="$(cd "$(dirname "$0")" && pwd)"
JAR="$DIR/gradle/wrapper/gradle-wrapper.jar"
if [ -f "$JAR" ]; then
  exec java -classpath "$JAR" org.gradle.wrapper.GradleWrapperMain "$@"
fi
echo "gradle-wrapper.jar tidak ditemukan. Menggunakan 'gradle' global."
exec gradle "$@"
