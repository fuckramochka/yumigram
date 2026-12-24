#!/usr/bin/env bash
# Run actual Android-independent Yumigram JUnit sources, without Gradle or network.
set -euo pipefail
: "${HOST_JUNIT_CLASSPATH:?Set HOST_JUNIT_CLASSPATH to JUnit 4.13.2, Hamcrest Core 1.3 and org.json 20240303 JARs}"
root="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd)"
main="$root/TMessagesProj/src/main/java/org/telegram"
test="$root/TMessagesProj/src/test/java/org/telegram"
style="$main/messenger/yumigram/style"
work="$(mktemp -d)"
trap 'rm -rf -- "$work"' EXIT

# Intentional allowlist. Unknown tests must not be silently discovered, stubbed
# or skipped: Android/framework and unrelated broadcast suites run separately.
sources=(
  "$main"/ui/{YumiDockOrder,PickerPreviewSizing,ProfilePhotoLegibility,ProfileV2CardContrast}.java
  "$main"/ui/Components/glass/Md3NavigationLabelSizing.java
  "$main"/ui/music/{LrcParser,LyricsMatcher,MusicFormatUtils,PendingQueueRemoval}.java
  "$main"/messenger/MusicQueueOrder.java
  "$main"/messenger/yumigram/player/{FavoriteReferences,FavoriteWriteQueue}.java
  "$main"/messenger/yumigram/tiktok/TikTokUrlParser.java
  "$style"/{AppBarMetrics,ChatListMetrics,ComposerMetrics,FilterTabsMetrics,IconTokens,InterfaceLayout,InterfaceStyle,InterfaceStyleSelection,MaterialTokens,MenuMetrics,MessageMetrics,MotionTokens,PlayerMetrics,ProfileMetrics,ReactionMetrics,SettingsMetrics,SettingsTextLayout,ShapeTokens,SpacingTokens,StyleSpec,TypeTokens,UiVariantProfile}.java
)
classes=(
  org.telegram.ui.YumiDockOrderTest
  org.telegram.ui.PickerPreviewSizingTest
  org.telegram.ui.ProfilePhotoLegibilityTest
  org.telegram.ui.ProfileV2CardContrastTest
  org.telegram.ui.Components.glass.Md3NavigationLabelSizingTest
  org.telegram.ui.music.LrcParserTest
  org.telegram.ui.music.LyricsMatcherTest
  org.telegram.ui.music.PendingQueueRemovalTest
  org.telegram.messenger.yumigram.player.FavoriteWriteQueueTest
  org.telegram.messenger.yumigram.player.FavoriteCrossPlayerTest
  org.telegram.ui.music.MusicFormatUtilsTest
  org.telegram.ui.music.MusicQueueOrderTest
  org.telegram.messenger.yumigram.style.StyleTokensTest
  org.telegram.messenger.yumigram.style.InterfaceStyleSelectionTest
  org.telegram.messenger.yumigram.style.SettingsTextLayoutTest
  org.telegram.messenger.yumigram.tiktok.TikTokUrlParserTest
)
for cls in "${classes[@]}"; do
  # Keep the prefix path intact: replace dots in the class name only.
  suffix="${cls#org.telegram.}"
  sources+=("$test/${suffix//./\/}.java")
done

java -m jdk.compiler/com.sun.tools.javac.Main -source 17 -target 17 -Xlint:-options \
  -cp "$HOST_JUNIT_CLASSPATH" -d "$work" "${sources[@]}"
java -cp "$work:$HOST_JUNIT_CLASSPATH" org.junit.runner.JUnitCore "${classes[@]}"
