#!/data/data/com.termux/files/usr/bin/bash
# ChronoGlass Termux + Root Probe for HK11 Pro Max / HK12 Pro Max
# Usage: bash hk_ble_probe.sh
OUT="/sdcard/Download/hk_watch_ble_dump.txt"
echo "=== HK11/HK12 Pro Max Bluetooth Root Dump ($(date)) ===" > "$OUT"

echo -e "\n--- 1. Connected & Bonded Bluetooth Devices ---" >> "$OUT"
su -c "dumpsys bluetooth_manager | grep -E -A 6 -i 'HK12|HK11|HK10|Watch|WearFit|Bonded|GattService|mClientMap|AdapterProperties'" >> "$OUT" 2>&1

echo -e "\n--- 2. Android GATT Cache Files (/data/misc/bluetooth/gatt_cache_*) ---" >> "$OUT"
su -c "ls -la /data/misc/bluetooth/" >> "$OUT" 2>&1
su -c "for f in /data/misc/bluetooth/gatt_cache_*; do echo 'FILE:' \$f; xxd \$f | head -n 40; done" >> "$OUT" 2>&1

echo -e "\n--- 3. HCI Snoop Log Locations ---" >> "$OUT"
su -c "find /data/misc/bluetooth/logs /sdcard -maxdepth 3 -name '*btsnoop*' 2>/dev/null" >> "$OUT" 2>&1

echo "Done! Saved to: $OUT"
cat "$OUT" | head -n 60
