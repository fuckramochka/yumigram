#!/usr/bin/env bash
# Android-independent reference motion, gesture and owner/selection checks.
set -euo pipefail
root="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/../.." && pwd)"
src="$root/TMessagesProj/src/main/java"
qa="$root/Tools/standard-tests"
tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT
"${JAVAC:-javac}" --release 17 -d "$tmp" \
    "$src/org/telegram/ui/Components/yumior/YumiorOrbitPhysics.java" \
    "$src/org/telegram/ui/Components/yumior/YumiorOrbitGesture.java" \
    "$src/org/telegram/ui/Components/yumior/YumiorOrbitMotion.java" \
    "$src/org/telegram/messenger/yumigram/style/InterfaceStyle.java" \
    "$src/org/telegram/ui/YumiDepthOrbitSession.java" \
    "$src/org/telegram/ui/YumiSettingsPresentation.java" \
    "$qa/YumiorOrbitPhysicsCheck.java" "$qa/OrbitGestureAudit.java" \
    "$qa/OrbitPhysicsAudit.java" "$qa/OrbitSessionAudit.java" \
    "$qa/OrbitMotionAudit.java" "$qa/YumiorOrbitLifecycleCheck.java" \
    "$qa/SettingsPresentationAudit.java" "$qa/YumiorOrbitBoundsRegression.java" "$qa/YumiorOrbitGeometryCheck.java"
java -cp "$tmp" YumiorOrbitPhysicsCheck
java -cp "$tmp" org.telegram.ui.Components.yumior.OrbitGestureAudit
java -cp "$tmp" org.telegram.ui.Components.yumior.OrbitPhysicsAudit
java -cp "$tmp" org.telegram.ui.OrbitSessionAudit
java -cp "$tmp" org.telegram.ui.Components.yumior.OrbitMotionAudit
java -cp "$tmp" YumiorOrbitLifecycleCheck
java -cp "$tmp" org.telegram.ui.SettingsPresentationAudit
java -cp "$tmp" YumiorOrbitBoundsRegression
java -cp "$tmp" YumiorOrbitGeometryCheck
