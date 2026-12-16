#!/usr/bin/env bash
# Starts the virtual desktop (Xvfb + openbox + x11vnc + noVNC on :6080), then runs the container command.
set -u

DISPLAY="${DISPLAY:-:1}"
GEOMETRY="${SCREEN_GEOMETRY:-1920x1080x24}"
export DISPLAY

rm -f "/tmp/.X${DISPLAY#:}-lock" "/tmp/.X11-unix/X${DISPLAY#:}"

Xvfb "$DISPLAY" -screen 0 "$GEOMETRY" -nolisten tcp >/tmp/xvfb.log 2>&1 &

# Wait (up to ~10s) for the X server to accept connections.
for _ in $(seq 1 50); do
  [ -S "/tmp/.X11-unix/X${DISPLAY#:}" ] && break
  sleep 0.2
done

openbox >/tmp/openbox.log 2>&1 &
x11vnc -display "$DISPLAY" -forever -shared -nopw -rfbport 5900 -quiet >/tmp/x11vnc.log 2>&1 &
websockify --web /usr/share/novnc 6080 localhost:5900 >/tmp/novnc.log 2>&1 &

echo "ProcessCene desktop: http://localhost:6080/vnc.html?autoconnect=1&resize=scale"

exec "$@"
