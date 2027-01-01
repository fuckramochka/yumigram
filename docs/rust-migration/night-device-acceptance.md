# Device acceptance after the Rust night build

A signed QA APK can contain all compiled native symbols and still need real
Android verification. Do not infer user-device speed from host fixture tests.
Use the same phone, app state, locale, thermal state and refresh rate for
baseline and QA observations. Preserve the existing app data and account;
never clear app data just to install a candidate.

## First-use smoke (private test data or synthetic media)

1. Install the exact signed QA APK over the existing compatible package. Check
   normal launch, account selection, Settings, language and appearance.
2. Open the chat list, change folder/pin filters, search contacts and settings;
   confirm stable order, titles and results.
3. Open emoji-heavy/long messages and a complex rich-text message; verify
   ordinary text, emoji counter, spans, links and scroll behavior.
4. Open Yumior and Profile V2; check that bubble order, touch, release, back,
   selected outline and animation match the baseline.
5. Open music library Artists/Albums/favorites with blank and rapid-changing
   queries; check rows, ordering, download flags, back navigation and LRC timing.
6. Play voice messages and circular video messages, seek, close/reopen, switch
   round shapes; check progress/shadows, visualizer, pause and resume.
7. Test ordinary video export and local PCM workflow with synthetic clip; no
   user file mutation beyond the normal requested output.
8. Open a synthetic SVG preview and a local ID3 media fixture; verify rejection
   of malformed input, correct title/tags and visible preview.
9. Open photo enhancement, stickers with alpha and sticker boundary editor;
   compare pixels/outline and interaction, not just appearance of a menu.
10. Toggle wallpaper dark mask and source colors, then reopen; verify unchanged
    appearance and no crash.
11. Open a known compatible plugin and default settings screens; confirm
    ordinary route and public interface compatibility.
12. Switch languages and accounts normally without using personal test data
    as benchmark input; do not send private conversation contents to an agent.

## Measurements and stop conditions

- Record exact APK SHA, public signer fingerprint, software version and device.
  Store only measurement summaries/synthetic fixtures; no credentials or chat
  dumps. If logging is needed, use narrow crash excerpts without private data.
- Repeat cold-start and warm-start trials, chat scroll/render p50/p95/p99 frame
  times, long-list operations, media decode/shape transitions and memory PSS.
  For energy comparisons keep screen brightness, playback/network workload and
  device temperature comparable over a sufficiently long controlled run.
- If any incorrect output/crash/identity regression appears, stop that QA test
  and reinstall the known-compatible signed rollback package. Do not delete
  the existing app/account data. The ordinary source build keeps the original
  Java/C owners when the QA experiment property is not exactly true.
- A full actual APK verification receipt establishes build/packaging/signature,
  not the runtime selection of each path or real-device performance. Device
  acceptance and the release gates remain independent.
