#!/usr/bin/env python3
"""Production action-input/geometry regression. Android rendering is tested separately."""
from pathlib import Path
import subprocess
import tempfile

root = Path(__file__).resolve().parents[2]
components = root / "TMessagesProj/src/main/java/org/telegram/ui/Components"
view = (components / "ProfileActionsView.java").read_text()
profile = (components.parent / "ProfileActivity.java").read_text()
# Check the actual render source, not an unrelated model. These guards bind the
# compiled geometry policy to the drawing/positioning and touch/a11y entry points.
assert "new ProfileActionsView(context, getActionsRowHeight()," in profile
assert "ProfileLayoutSelector.useUserV2Actions(getProfileLayout())" in profile
assert "actionsView.clipHeight = avatarContainer.getY() + vh;" in profile
assert "ProfileV2ActionGeometry.pitch(" in view
assert "ProfileV2ActionGeometry.visibleBottom(" in view
assert "actionInputBounds(action, inputBounds) && inputBounds.contains(x, y)" in view
assert "if (actionInputBounds(action, inputBounds)) {" in view
assert "if (!actionInputBounds(action, inputBounds)) return null;" in view
assert "if (!actionInputBounds(button, inputBounds)) return false;" in view
assert "if (onActionClickListener != null && (!isProfileV2() || actionInputBounds(finalHit, inputBounds)))" in view
assert "clipHeight >= 0f ? clipHeight - getY() : Float.POSITIVE_INFINITY" in view
assert "if (!isShown()) return false;" in view
assert "float alphaFraction2 = Utilities.clamp01((fraction - 0.4f) / 0.6f)" in view

with tempfile.TemporaryDirectory() as temp:
    subprocess.run(["java", "-m", "jdk.compiler/com.sun.tools.javac.Main", "-d", temp, str(components / "ProfileV2ActionGeometry.java"),
                    str(Path(__file__).with_name("ProfileV2ActionGeometryCheck.java"))], check=True)
    subprocess.run(["java", "-cp", temp, "org.telegram.ui.Components.ProfileV2ActionGeometryCheck"], check=True)
