#!/usr/bin/env python3
"""Source-wired regression for the actual BitmapSections corner compositing path."""
from pathlib import Path
import subprocess
import tempfile
root = Path(__file__).resolve().parents[2]
ui = root / "TMessagesProj/src/main/java/org/telegram/ui"
profile = (ui / "ProfileActivity.java").read_text()
recycler = (ui / "Components/RecyclerListView.java").read_text()
decoration = (ui / "Components/BitmapSectionsItemDecoration.java").read_text()
mask = (ui / "ProfileV2CornerMask.java").read_text()
# Actual list and corner callback share a list-local gradient, not a global color.
assert "drawProfileV2ListBackground(canvas)" in profile
assert "profileV2BackgroundPaint.setShader(profileV2BackgroundGradient)" in profile
assert "updateProfileV2Gradients(getWidth(), getHeight());\n            return profileV2CornerMask.draw(canvas, profileV2BackgroundGradient" in profile
assert "if (!isProfileV2User() || topView == null || !topView.hasColorById\n                    || getWidth() <= 0 || getHeight() <= 0)" in profile
assert "final int offset = Math.round(listView.getY());" in profile
assert "new LinearGradient(0, -offset, 0, dp(437) - offset, colors, stops" in profile
assert "listView.setSections(dp(16), dp(26), false)" in profile
# The old bitmap path stays default; both stable and animated corners delegate.
assert "protected boolean drawBitmapSectionCornerBackground" in recycler
assert "float left, float top, float right, float bottom) {\n        return false;" in recycler
assert "if (!drawBackground && parent.drawBitmapSectionCornerBackground(canvas, corner, left, top, right, bottom))" in decoration
assert "bitmapCanvas.drawColor(backgroundPaint.getColor())" in decoration
assert "drawAnimatedCorners(canvas)" in decoration and "drawStableCorners(canvas)" in decoration
assert "drawCorner(canvas, 0, left, top" in decoration and "drawCorner(canvas, 3, right - scaledSize" in decoration
# No geometry objects or shader constructed per-frame by the new painter.
assert mask.count("new Paint(") == 1 and mask.count("new Path()") == 1
draw = mask.split("boolean draw(",1)[1]
assert "new " not in draw
assert "path.setFillType(Path.FillType.EVEN_ODD)" in draw
assert "paint.setShader(backdrop)" in draw
assert "canvas.clipRect(left, top, right, bottom)" in draw
assert "canvas.restoreToCount(saved)" in draw
with tempfile.TemporaryDirectory() as tmp:
    compile_command = ["java", "-m", "jdk.compiler/com.sun.tools.javac.Main", "-d", tmp,
                       str(ui / "ProfileV2CornerGeometry.java"),
                       str(Path(__file__).with_name("ProfileV2CornerGeometryCheck.java"))]
    subprocess.run(compile_command, check=True)
    subprocess.run(["java", "-Djava.awt.headless=true", "-cp", tmp, "org.telegram.ui.ProfileV2CornerGeometryCheck"], check=True)
