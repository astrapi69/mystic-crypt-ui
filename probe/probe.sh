#!/usr/bin/env bash
# runs inside the session of the window manager
echo "DISPLAY=$DISPLAY WAYLAND_DISPLAY=$WAYLAND_DISPLAY auto-maximize=$(gsettings get org.gnome.mutter auto-maximize)"
python3 probe/panel.py &
panel=$!
sleep 3
xprop -root _NET_SUPPORTING_WM_CHECK _NET_WORKAREA
xwininfo -name panel | grep -E 'Absolute|Width|Height|Map State'
for screen in 0 1; do
  for variant in "filled old restore" "filled old maximize,restore" "early old restore" "early new restore" "early new restore,maximize,restore"; do
    for round in 1 2; do
      echo "-- round $round"
      # the variant is three words, one argument each
      # shellcheck disable=SC2086
      timeout 60 java -cp "$PROBE_CP" probe/RestoreProbe.java $variant "$screen" 2>&1
    done
  done
done
kill "$panel"
echo "probe finished"
