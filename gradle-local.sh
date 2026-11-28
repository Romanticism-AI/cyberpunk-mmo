#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
ver=9.2.1
root=.gradle-local
exe="$root/gradle-$ver/bin/gradle"
if [[ ! -x "$exe" ]]; then
  mkdir -p "$root"
  url="https://services.gradle.org/distributions/gradle-$ver-bin.zip"
  zip="$root/gradle-$ver-bin.zip"
  curl --fail --location "$url" -o "$zip"
  expected=$(curl --fail --location "$url.sha256" | awk '{print $1}')
  echo "$expected  $zip" | sha256sum -c -
  unzip -q -o "$zip" -d "$root"
  rm "$zip"
fi
if [[ $# -eq 0 ]]; then set -- build --stacktrace; fi
exec "$exe" "$@"
