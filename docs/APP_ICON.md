# App icon and robot

The robot is the app's own drawing: a white phone for a body, a navy face with mint eyes,
a brush to stand on. Cobalt (#2855E7) to turquoise (#00C9B1) ground. No text in the icon.
No outside artwork, font or stock image is used in it.

- `store-assets/render_art.py` draws every file below from the same shapes.
- `drawable-xxxhdpi/ic_launcher_foreground_art.png`: adaptive icon foreground.
- `drawable-xxxhdpi/ic_launcher_legacy_art.png`: full square for older launchers.
- `drawable-xxxhdpi/ic_launcher_monochrome_art.png`: themed icon (Android 13+).
- `drawable-*/ic_stat_watch.png`: notification icon.
- `store-assets/icon-512.png`, `store-assets/feature-graphic-1024x500.png`: Play art.
- In the app the robot is our own 3D model (`scripts/art/robot3d.py`), rendered as seven short films (`robot_moves.py`, `pack_android.py`) and played by `ui/robot/Robot.kt`. With animations off a still is shown.
