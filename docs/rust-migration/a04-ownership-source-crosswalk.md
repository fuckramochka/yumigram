# A04 — звірка ownership карти з джерельним кодом

Це read-only crosswalk до A04 `OWNERSHIP.md`. Він перевіряє, чи названі джерельні межі справді видимі у поточному дереві, і відділяє координаційне призначення writer від runtime ownership. Це не змінює A04 і не є дозволом на production правки.

## Спостережені межі

| Область | Джерельний доказ | Наслідок для A04 |
|---|---|---|
| Музична бібліотека | `MusicLibraryDialog` тримає `indexedSongs`/`visibleRows`, викликає `MusicLibraryFilter.snapshot/project`, застосовує `DiffUtil` та формує queue у `TMessagesProj/src/main/java/org/telegram/ui/music/MusicLibraryDialog.java`. | Java dialog наразі є спостережуваним власником UI projection і callback/queue маршруту. Ізольована Rust projection сама собою не дає права перемістити цей writer. |
| Музичне відтворення | `MediaController.setPlaylist(...)`, `setPlaylistPreservingOrder(...)`, `playMessage(...)` містять playlist/playback entry points у `TMessagesProj/src/main/java/org/telegram/messenger/MediaController.java`. | Rust projection не стає playback writer: playlist і playback effects лишаються у чинному Android controller, доки окрема реалізація та parity не доведені. |
| Media stream | `FileStreamLoadOperation.open/read/close` реалізує stream lifecycle у `TMessagesProj/src/main/java/org/telegram/messenger/FileStreamLoadOperation.java`; `VideoPlayer` реалізує Android player listener/control surface у `TMessagesProj/src/main/java/org/telegram/ui/Components/VideoPlayer.java`. | G-series boundaries треба трактувати як обчислення поруч із чинним stream/player owner; не як новий Rust media/session owner. Source audit не підтверджує fallback integration. |
| Profile/Orbit | `ProfileGiftsView` виконує `dispatchDraw`, `prepareGiftFrames` та frame-level liquid/sparkle work; `ProfileGiftOrbit` містить окрему Java модель геометрії/стану. | Чистий geometry candidate може мати окремий bounded input/output контракт; view, draw і gesture owner лишається Android кодом. Наявність окремого класу не доводить, що він сьогодні єдиний solver у всіх UI шляхах. |
| MTProto | `EngineHost` створює/знищує session та передає події; `ConnectionsManagerEngine` викликає create/destroy/send/cancel у `TMessagesProj/jni/tgnet/`. | Це чинна native/session межа, не порожнє місце для універсального нового writer. A04 coordinator assignment не змінює існуюче runtime ownership. |

## Уточнення формулювань A04

- Таблиця A04 призначає **хто має писати файл у межах цього спільного Wave 0 worktree**. Вона не встановлює git-author, upstream maintainer або єдиного runtime owner; вступ A04 це вже обмежує.
- Правило «production source — лише явно призначений ticket owner» є координаційним change-control правилом. Воно не є доказом, що legacy шлях має готовий Rust fallback. Для кожного slice fallback треба показати в коді та перевірити окремим gate.
- Спостережені Java/native owner-и вище — поточні entry points, а не повна карта всіх шляхів: цей crosswalk перевірив лише вказані bounded areas, не кожен caller чи callback.
- A04 називає `DATA_CONTRACT.md`, Java test diff і generated/tool directories як артефактні write-owner обмеження. Це корисні правила роботи, але вони не дозволяють робити висновки про поведінку цих модулів без окремого source/test audit.

## Висновок

Джерела підтверджують обережну позицію A04: shared-worktree file writers і production runtime owners — різні речі. Наявні конкретні entry points у Java UI/media та native MTProto означають, що будь-яка Rust міграція потребує окремого вузького contract і evidence; поточна ownership карта не свідчить про існуючий Rust wiring або fallback для нових кандидатів.
