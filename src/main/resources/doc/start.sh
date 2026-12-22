#!/bin/bash
# The launcher the desktop entry runs: it finds a Java 25 or newer and starts the application with
# it (#1009). Which Java and which flags is decided in find-java.sh, which mystic-crypt sources
# too. When no Java fits, the reason goes to standard error, to a dialog or notification where
# zenity or notify-send exist, and the exit code is non-zero. When the Java is a Java 25 whose
# Base64 decoder needs an update, the warning goes the same ways, the dialog beside the starting
# application instead of before it.

SELF="$(readlink -f "$0" 2>/dev/null || echo "$0")"
DIR="${SELF%/*}"

if ! . "$DIR/find-java.sh"; then
  echo "Mystic Crypt UI cannot start: $DIR/find-java.sh is missing. Install the application again." >&2
  exit 1
fi

# shows the second argument in a zenity dialog of the type the first names (error, warning), or
# in a notification where there is no zenity, or nowhere
show() {
  if command -v zenity > /dev/null; then
    zenity "--$1" --no-markup --title "Mystic Crypt UI" --text "$2"
  elif command -v notify-send > /dev/null; then
    notify-send "Mystic Crypt UI" "$2"
  fi
}

if find_java; then
  if [ -n "$JAVA_WARNING" ]; then
    echo "Mystic Crypt UI: $JAVA_WARNING" >&2
    # in a subshell of its own, so that the dialog neither holds up the start nor stays a child of java
    (show warning "$JAVA_WARNING" > /dev/null 2>&1 &)
  fi
  exec "$FOUND_JAVA" "${JVM_FLAGS[@]}" -jar "$DIR/mystic-crypt-ui.jar" "$@"
fi

message="Mystic Crypt UI needs Java $MINIMUM_JAVA or newer and cannot start. Tried:$JAVA_REPORT"$'\n'"Install a Java $MINIMUM_JAVA JDK and start the application again."
echo "$message" >&2
show error "$message"
exit 1
