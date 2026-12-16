# App icon source

`app-icon-source.webp` — the owner's chosen icon (1254×1254): white leaping cat silhouette on a
blue vertical gradient (lighter blue at the top, darker at the bottom), drawn inside a rounded
square with a white margin.

This file is design input only, not an Android resource. It is turned into the launcher icon in
**M12** (see `progress.md`):

- Adaptive icon (`mipmap-anydpi/ic_launcher.xml`): background layer = the blue gradient,
  foreground layer = the white cat inside the 66 dp safe zone of the 108 dp canvas; the launcher
  applies its own mask, so the baked-in rounded square and white margin are not used.
- Monochrome layer (themed icons, Android 13+) = the cat silhouette alone.
- Prefer vector drawables (trace the silhouette) over bitmaps; if bitmaps are used, generate the
  densities from a higher-resolution original if the owner has one.
- Reference `android:icon` / `android:roundIcon` in the manifest; this also clears the
  `MissingApplicationIcon` lint warning.
