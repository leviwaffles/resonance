#!/bin/sh
# Minimal wrapper launcher. If gradle/wrapper/gradle-wrapper.jar is missing,
# open the project in Android Studio (it uses its own Gradle) or run `gradle wrapper`.
APP_HOME=$(cd "$(dirname "$0")" && pwd)
exec java -classpath "$APP_HOME/gradle/wrapper/gradle-wrapper.jar" org.gradle.wrapper.GradleWrapperMain "$@"
