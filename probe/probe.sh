#!/usr/bin/env bash
# runs inside the session of the window manager
echo "DISPLAY=$DISPLAY WAYLAND_DISPLAY=$WAYLAND_DISPLAY auto-maximize=$(gsettings get org.gnome.mutter auto-maximize)"
xprop -root _NET_SUPPORTING_WM_CHECK _NET_WORKAREA
for opened in filled maximized; do
  for restored in menu state; do
    for round in 1 2 3; do
      echo "-- round $round"
      timeout 60 java -cp "$PROBE_CP" probe/RestoreProbe.java "$opened" "$restored" 2>&1
    done
  done
done
echo "probe finished"
