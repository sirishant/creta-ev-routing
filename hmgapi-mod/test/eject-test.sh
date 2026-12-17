#!/bin/sh
# Cooperative hand-off against a mock vold mount, clock, and USB writer.
set -eu
cd "$(dirname "$0")/../.."
T=$(mktemp -d)
trap 'rm -rf "$T"' EXIT
export USB_PROC=$T/proc USB_SYS=$T/sys USB_DRIVE_PEER=$T/peer HMGAPI_DATA=$T/status
export EVLOG_SRC=$T/src EVLOG_PASSES=1 USB_IDLE_S=0 PATH=$T/bin:$PATH
D=$T/usb0/egmp-aa-ev-logs
export D T
mkdir -p "$D" "$T/bin" "$T/status" "$T/src" "$T/peer" "$USB_PROC/self" "$USB_PROC/sys/kernel/random" "$USB_SYS/dev/block/8:2"
echo abc > "$USB_PROC/sys/kernel/random/boot_id"
echo '100.0 999' > "$USB_PROC/uptime"
echo '21 7 8:2 / /mnt/media_rw/usb0 rw - vfat' > "$USB_PROC/self/mountinfo"
echo '1 2 3 4 5 6 7 8 0 0 0' > "$USB_SYS/dev/block/8:2/stat"
cat > "$T/bin/hmgapid" <<'SH'
#!/bin/sh
case "$1" in
  usb) echo "$D" ;;
  setting-get) [ ! -f "$T/feed" ] || echo '{"ev_log_usb_only":true}' ;;
esac
SH
echo '#!/bin/sh
[ ! -f "$T/sync-fail" ] || exit 1
echo sync >> "$T/trace"' > "$T/bin/sync"
echo '#!/bin/sh
exit 0' > "$T/bin/am"
echo '#!/bin/sh
cat "$T/feed"' > "$T/bin/logcat"
chmod +x "$T/bin/"*
hold=$T/peer/eject-hold
ack=$T/status/eject-paused
run() { mksh hmgapi-mod/scripts/offload.sh > "$T/output"; }
echo one > "$T/src/a.csv"
echo 'abc usb0.21-8:2 220' > "$hold"
touch "$T/sync-fail"
run
[ ! -f "$ack" ] && [ ! -f "$D/a.csv" ] || exit 1
echo 'ok  sync failure withholds ack and stops writes'
rm "$T/sync-fail"
run
cmp "$hold" "$ack"
[ ! -f "$D/a.csv" ]
[ "$(stat -c %a "$ack")" = 600 ]
echo 'ok  correct mount paused with private matching ACK'
for bad in 'xyz usb0.21-8:2 220' 'abc usb0.22-8:2 220' 'abc usb0.21-8:2 100' 'abc usb0.21-8:2 221' 'abc usb0.21-8:2 x'; do
    echo "$bad" > "$hold"
    run
    [ ! -f "$ack" ]
    cmp "$T/src/a.csv" "$D/a.csv"
    rm "$D/a.csv"
done
echo 'ok  boot, mount identity, expired, excessive and malformed claims ignored'
rm "$hold"
echo two > "$T/src/b.csv"
cat > "$T/bin/cp" <<'SH'
#!/bin/sh
echo 'abc usb0.21-8:2 150' > "$T/peer/eject-hold"
[ ! -f "$T/status/eject-paused" ] || exit 1
/bin/cp "$@"
SH
chmod +x "$T/bin/cp"
run
cmp "$hold" "$ack"
cmp "$T/src/a.csv" "$D/a.csv"
[ ! -f "$D/b.csv" ]
rm "$T/bin/cp" "$hold"
run
cmp "$T/src/b.csv" "$D/b.csv"
[ ! -f "$ack" ]
echo 'ok  finish active file, pause before second, resume on release'
cat > "$T/feed" <<'F'
B 123 egmp-test-
H t,soc
E
R 123 10,20
R 123 11,21
F
# Supply row two only after the first has been appended.
cat > "$T/bin/logcat" <<'SH'
#!/bin/sh
head -4 "$T/feed"
for i in $(seq 1 100); do
    grep -q '10,20' "$D/egmp-test-001.csv" 2>/dev/null && break
    sleep 0.02
done
echo 'abc usb0.21-8:2 160' > "$T/peer/eject-hold"
tail -1 "$T/feed"
SH
run
cmp "$hold" "$ack"
grep -q '10,20' "$D/egmp-test-001.csv"
if grep -q '11,21' "$D/egmp-test-001.csv"; then exit 1; fi
echo 'ok  stream pauses between rows'
