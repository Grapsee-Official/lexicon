#!/usr/bin/env bash
# Read-only device eligibility/evidence check. Never install, launch or change a handset.
set -euo pipefail
if [ "$#" -ne 2 ]; then echo "usage: $0 PHYSICAL_DEVICE_SERIAL EVIDENCE_DIRECTORY" >&2; exit 2; fi
serial="$1"; out="$2"; mkdir -p "$out"
a(){ adb -s "$serial" "$@"; }
test "$(a get-state)" = device
model="$(a shell getprop ro.product.model | tr -d '\r')"
sdk="$(a shell getprop ro.build.version.sdk | tr -d '\r')"
abi="$(a shell getprop ro.product.cpu.abilist | tr -d '\r')"
emu="$(a shell getprop ro.kernel.qemu | tr -d '\r')"
ram="$(a shell cat /proc/meminfo | tr -d '\r' | awk '/^MemTotal:/{print $2}')"
if [[ "$serial" == emulator-* || "$emu" == 1 ]]; then echo "Emulator not eligible" >&2; exit 1; fi
{
  echo "model=$model"
  echo "sdk=$sdk"
  echo "abi=$abi"
  echo "kernel_reported_memtotal_kib=$ram"
  echo "commit=$(git rev-parse HEAD)"
  echo "utc=$(date -u +%FT%TZ)"
  echo "status=preflight_only_not_acceptance"
  a shell getprop ro.product.manufacturer
  a shell getprop ro.board.platform
  a shell df -h /data
  a shell dumpsys battery
} > "$out/device.txt"
if ! [[ "$sdk" =~ ^[0-9]+$ ]] || (( sdk < 24 )); then echo "BLOCKED: SDK below app minimum"; exit 1; fi
if ! [[ ",$abi," == *,arm64-v8a,* ]]; then echo "BLOCKED: physical ARM64 ABI not available in current test build"; exit 1; fi
echo "Device preflight completed; verify actual hardware identity, RAM and Moto G reference-model eligibility independently."
echo "No physical compatibility or performance test was run."
