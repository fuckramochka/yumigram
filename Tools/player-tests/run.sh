#!/usr/bin/env bash
set -euo pipefail
root="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/../.." && pwd)"
temp="$(mktemp -d)"
trap 'rm -rf -- "$temp"' EXIT
java -m jdk.compiler/com.sun.tools.javac.Main -source 17 -target 17 -Xlint:-options -d "$temp" \
    "$root/TMessagesProj/src/main/java/org/telegram/ui/music/"{TrackSeekGesture,PlayerPositionClock,PlaybackSpeedSlider,MusicLibraryOwner,MusicLibraryDelivery,LyricsRequestPolicy,LrcParser,LyricsRowHighlight,LyricsSpring,SeekBarInput}.java \
    "$root/TMessagesProj/src/main/java/org/telegram/messenger/yumigram/player/"{EndOfTrackTimer,EqualizerCurvePlan}.java \
    "$root/TMessagesProj/src/main/java/org/telegram/messenger/"{PlaybackProgressTicker,MusicPrefetchPlan,PendingAudioSeek,FilePrefetchGate}.java \
    "$root/TMessagesProj/src/main/java/org/telegram/ui/MiniPlayerTrackAction.java" \
    "$root/Tools/player-tests/"{TrackSeekGestureTest,PlayerPositionClockTest,PlaybackSpeedSliderTest,EndOfTrackTimerTest,PlaybackProgressTickerTest,MusicLibraryOwnerTest,MusicPrefetchPlanTest,MusicLibraryDeliveryTest,PendingAudioSeekTest,FilePrefetchGateTest,MiniPlayerTrackActionTest,LyricsRequestPolicyTest,LyricsRowHighlightTest,LrcParserPropertyTest,LyricsSpringTest,SeekBarInputTest,EqualizerCurvePlanTest}.java
java -cp "$temp" org.telegram.ui.music.TrackSeekGestureTest
java -cp "$temp" org.telegram.ui.music.PlayerPositionClockTest
java -cp "$temp" org.telegram.ui.music.PlaybackSpeedSliderTest
java -cp "$temp" org.telegram.messenger.yumigram.player.EndOfTrackTimerTest
java -cp "$temp" org.telegram.messenger.PlaybackProgressTickerTest
java -cp "$temp" org.telegram.ui.music.MusicLibraryOwnerTest
java -cp "$temp" org.telegram.messenger.MusicPrefetchPlanTest
java -cp "$temp" org.telegram.ui.music.MusicLibraryDeliveryTest
java -cp "$temp" org.telegram.messenger.PendingAudioSeekTest
java -cp "$temp" org.telegram.messenger.FilePrefetchGateTest
java -cp "$temp" org.telegram.ui.MiniPlayerTrackActionTest
java -cp "$temp" org.telegram.ui.music.LyricsRequestPolicyTest
java -cp "$temp" org.telegram.ui.music.LyricsRowHighlightTest
java -cp "$temp" org.telegram.ui.music.LyricsSpringTest
python3 "$root/Tools/player-tests/check_lyrics_spring_route.py"
python3 "$root/Tools/player-tests/check_lyrics_negative_cache.py"
python3 "$root/Tools/player-tests/check_lyrics_import_cache.py"
python3 "$root/Tools/player-tests/check_player_advanced_controls.py"
python3 "$root/Tools/player-tests/check_player_modal_retirement.py"
java -cp "$temp" org.telegram.ui.music.SeekBarInputTest
java -cp "$temp" org.telegram.messenger.yumigram.player.EqualizerCurvePlanTest
java -Xmx128m -cp "$temp" org.telegram.ui.music.LrcParserPropertyTest
java "$root/Tools/player-tests/PlayerJavacParse.java" \
    "$root/TMessagesProj/src/main/java/org/telegram/messenger/"{MediaController,FileLoader}.java \
    "$root/TMessagesProj/src/main/java/org/telegram/messenger/yumigram/player/"{YumiPlayerController,YumiMusicLibrary}.java \
    "$root/TMessagesProj/src/main/java/org/telegram/ui/music/"{YumiMusicPlayer,YumiMusicDockTab,YumiMusicDockLayout,YumiSeekBar,MusicLibraryController,LyricsRepository,SyncedLyricsView,LyricsSpring,YumiGlassSheet}.java \
    "$root/TMessagesProj/src/main/java/org/telegram/ui/YumiMiniPlayerView.java"
bash "$root/Tools/player-tests/run-queue-accessibility.sh"
