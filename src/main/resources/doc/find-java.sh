# Sourced by start.sh and mystic-crypt, never run on its own: the one place that says which Java the
# application runs on and with which flags (#1009). A menu start has no terminal and a session PATH
# of its own, and a terminal's PATH can hold an older default too, so the java found by name may be
# older than the application needs, which fails without a word. The order is the Java the
# installer ran on (the file installer-java-home, which the installer writes), then the PATH's.
#
# The starter sets DIR, its own resolved directory, before sourcing this. find_java then sets
# FOUND_JAVA to the first candidate that is Java MINIMUM_JAVA or newer and returns 0, or leaves
# what it tried in JAVA_REPORT, one line per candidate, and returns 1. What a starter does with a
# failure is its own: start.sh shows it, mystic-crypt writes it to standard error only. When the
# Java it found is a Java 25 older than BASE64_FIXED_JAVA, it also sets JAVA_WARNING, which a
# starter shows before it starts that Java anyway.

MINIMUM_JAVA=25

# The Base64 decoder of Java 25 before 25.0.5.1 has the security hole CVE-2026-114938 in its
# AVX-512 fast path (JDK-8393212, fixed in 25.0.5.1). -XX:-UseBASE64Intrinsics, below, turns that
# path off on every Java, and a starter on such a Java 25 asks for the update.
BASE64_FIXED_JAVA=25.0.5.1

# --sun-misc-unsafe-memory-access=allow: XStream, which reads and writes the database, asks once
# per start whether it may write fields through sun.misc.Unsafe by trying it. That method is
# deprecated for removal, so JDK 25 answers with a five line warning on every start. XStream falls
# back on its own when the call stops working, so this permits what it is going to do anyway.
# -XX:-UseBASE64Intrinsics is a product flag, which no -XX:+UnlockDiagnosticVMOptions has to
# precede (measured with -XX:+PrintFlagsFinal on Temurin 25.0.5 and 25.0.5.1).
JVM_FLAGS=(--add-opens java.base/java.time=ALL-UNNAMED --sun-misc-unsafe-memory-access=allow -XX:-UseBASE64Intrinsics)

# prints the version of the given java as java -version quotes it, for example 25.0.5.1 or 25-ea,
# nothing when it cannot be read; the 1.x scheme of Java 8 and older starts with 1
java_version() {
  local line
  while IFS= read -r line; do
    if [[ $line =~ version\ \"([0-9][^\"]*) ]]; then
      echo "${BASH_REMATCH[1]}"
      return
    fi
  done < <("$1" -version 2>&1)
}

# succeeds when the given version is a Java 25 older than BASE64_FIXED_JAVA; the parts are compared
# as numbers, a missing part reads as 0, and an early access build (25-ea) as the release it
# comes before
base64_decoder_outdated() {
  local part
  local -a found fixed
  IFS=. read -r -a found <<< "${1%%[!0-9.]*}"
  IFS=. read -r -a fixed <<< "$BASE64_FIXED_JAVA"
  [[ ${found[0]:-} == "${fixed[0]}" ]] || return 1
  for part in 1 2 3; do
    ((10#${found[part]:-0} < 10#${fixed[part]})) && return 0
    ((10#${found[part]:-0} > 10#${fixed[part]})) && return 1
  done
  return 1
}

installer_java() {
  local home=""
  [ -r "$DIR/installer-java-home" ] && IFS= read -r home < "$DIR/installer-java-home"
  [ -n "$home" ] && echo "$home/bin/java"
}

find_java() {
  local candidates=() installer path_java candidate version major
  FOUND_JAVA=""
  JAVA_REPORT=""
  JAVA_WARNING=""
  installer=$(installer_java)
  [ -n "$installer" ] && candidates+=("$installer")
  path_java=$(command -v java)
  [ -n "$path_java" ] && candidates+=("$path_java")
  for candidate in "${candidates[@]}"; do
    if [ ! -x "$candidate" ]; then
      JAVA_REPORT+=$'\n'"  $candidate: not found"
      continue
    fi
    version=$(java_version "$candidate")
    major=${version%%[!0-9]*}
    if [[ -n $major && $major -ge $MINIMUM_JAVA ]]; then
      FOUND_JAVA=$candidate
      if base64_decoder_outdated "$version"; then
        JAVA_WARNING="Java $version at $candidate has the security hole CVE-2026-114938 in its Base64 decoder. Update it to Java $BASE64_FIXED_JAVA or newer. Until then the starter turns the affected part of the decoder off with -XX:-UseBASE64Intrinsics and starts anyway."
      fi
      return 0
    fi
    JAVA_REPORT+=$'\n'"  $candidate: Java ${major:-unknown}"
  done
  [ -z "$JAVA_REPORT" ] && JAVA_REPORT=$'\n'"  no java found, neither the installer's nor one on the PATH"
  return 1
}
