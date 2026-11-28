#!/bin/sh
if [ -z "$JAVA_HOME" ] && [ -d "/c/Program Files/Android/openjdk/jdk-21.0.8" ]; then
  export JAVA_HOME="/c/Program Files/Android/openjdk/jdk-21.0.8"
fi
if [ -x "$HOME/.gradle/wrapper/dists/gradle-9.3.1-bin/gradle-9.3.1/bin/gradle" ]; then
  exec "$HOME/.gradle/wrapper/dists/gradle-9.3.1-bin/gradle-9.3.1/bin/gradle" "$@"
fi
if [ -x "$HOME/.gradle/wrapper/dists/gradle-9.3.1-all/9ot9r568e8zfvvd4mn8rbu1j0/gradle-9.3.1/bin/gradle" ]; then
  exec "$HOME/.gradle/wrapper/dists/gradle-9.3.1-all/9ot9r568e8zfvvd4mn8rbu1j0/gradle-9.3.1/bin/gradle" "$@"
fi
exec gradle "$@"
