# Yumigram badge size check

These sheets rasterize the real original SVGs at **1 pixel per dp**: stress size 14dp, current inline 16–20dp, and 24dp. They compare the settled frame over excerpted Day, Night, and Arctic outgoing theme fills. They are **SVG raster previews, not Android/APK screenshots**; the theme fill fallback and Inkscape antialiasing are illustrative. No SVG path, stroke width, palette source, owner, or gallery-size geometry was changed.

At inline sizes the interior Layers glyph was too close to its purple panel: 2.51:1 with Day text, 2.64:1 with Night text, 2.56:1 over the Arctic role example. The compact pass preserves the preferred text color if it already reaches 4.5:1; otherwise it selects the more legible black/white pigment on the tinted purple, obtaining 5.03:1, 7.97:1 and 4.93:1 on these examples. Color choices are cached per drawable/theme palette. This is **interior pigment vs. plate contrast**, not a claim that the outer silhouette achieves the same contrast over every possible custom bubble. The color-on-color Arctic role may still reduce exterior silhouette contrast; the pass intentionally does not guess a message background or add an outline.

Reproduce (optional preview tools: Python 3, Pillow, Inkscape):

```sh
python3 Tools/preview_badges.py /tmp/yumi-badges-before.png
python3 Tools/preview_badges.py /tmp/yumi-badges-after.png --adaptive
python3 Tools/check_badge_contrast.py
```

The last command runs the production selector on a plain Java 21 JVM, substituting the AndroidX RGB and contrast primitives. No Gradle, device or SDK is used. Check on-device rendering and any unusual user palettes separately.
