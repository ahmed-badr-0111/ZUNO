#!/usr/bin/env bash
set -Eeuo pipefail

echo "Waiting for Android package manager service..."
package_service_ready=false

for attempt in $(seq 1 30); do
  if adb shell cmd package list packages >/dev/null 2>&1; then
    package_service_ready=true
    echo "Android package manager is ready."
    break
  fi
  echo "Package manager not ready (attempt ${attempt}/30)."
  sleep 5
done

if [[ "${package_service_ready}" != "true" ]]; then
  echo "::error::Android package manager did not become ready."
  adb shell getprop | grep -E 'sys.boot_completed|init.svc.(zygote|zygote64|system_server)' || true
  adb shell service check package || true
  adb logcat -d -b all -t 3000 | grep -iE 'PackageManager|PackageManagerService|system_server|FATAL EXCEPTION' | tail -n 160 || true
  exit 1
fi

echo "Running Room persistence instrumentation tests..."
gradle --no-daemon :app:connectedDebugAndroidTest
