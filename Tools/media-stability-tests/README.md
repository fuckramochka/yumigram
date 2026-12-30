# T26 media stability regression checks

Run from repository root with Python 3 and JDK 17+ on PATH:

```
python3 Tools/media-stability-tests/check_playback_error_owner.py
python3 Tools/media-stability-tests/check_voice_visualizer.py
python3 Tools/media-stability-tests/check_round_stream.py
```

Optional environment variable `ANDROID_JAR` points to official API 36 for the scoped Handler/Looper compile. The voice check also accepts candidate checkout and an optional exact T25 baseline checkout as arguments; the round check accepts checkout then `--baseline` to reproduce old failures.

These fixtures execute actual extracted production code and exact stream source against synthetic Android and downloader boundaries. They do not claim real device, decoder, codec, network or crash-stack verification. On Android, test local and uncached voice/round messages, sequential playback, seeking, screen lock/unlock, rapid switching, chat/PiP transition and switching to music. Confirm no UI hang, no crash, retry possible after a real network failure; inspect the opt-in native crash report if an exit occurs.
