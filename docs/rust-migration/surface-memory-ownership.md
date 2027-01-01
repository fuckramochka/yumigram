# G06 — surface і bitmap ownership audit

Статичний source audit у поточному дереві `optimization`; це не вимір пам'яті й не device acceptance.

## Підтверджені межі

- `VideoPlayer` тримає посилання на `TextureView`, `SurfaceView` або `Surface` і передає вибраний output у ExoPlayer під час створення player (`TMessagesProj/src/main/java/org/telegram/ui/Components/VideoPlayer.java`, constructor та `setTextureView`/`setSurfaceView`/`setSurface`). `releasePlayer()` збільшує preparation generation, скидає visualizer і викликає `release()` для ExoPlayer/audio player, після чого зануляє їхні поля. Посилання на View/Surface само по собі тут не зануляється.
- `MediaController` і `PhotoViewer` використовують delegate `onSurfaceDestroyed` для випадку передавання SurfaceTexture між власниками. У MediaController callback може повернути `true` для ін'єкції texture у PhotoViewer; отже, не можна вважати, що кожен callback означає негайне знищення texture.
- `PhotoViewer.releasePlayer()` зберігає короткострокову позицію, скасовує UI callbacks і звільняє VideoPlayer. У кількох шляхах окремо від'єднує texture/surface view; треба зберегти саме їхню послідовність при будь-якій зміні.
- `TimelineView.VideoThumbsLoader` створює thumbnail bitmap у worker path і доставляє його на UI thread. `receiveFrame()` відхиляє й recycle-ить результат, якщо loader уже закритий; прийняті frames належать списку loader-а, а `destroy()` recycle-ить їх і звільняє `MediaMetadataRetriever`. Detail-frame worker звільняється окремо через `releaseDetailFrames()`.
- `MediaController` має явні проміжні bitmap recycle шляхи під час crop/composition. Це показує ручне ownership для тимчасових bitmap, але не є повним аудитом усіх image/cache owners.

## Висновки для Rust межі

Surface, SurfaceTexture, ExoPlayer, MediaCodec, Bitmap/Canvas і Android lifecycle лишаються Android-owned. Rust не повинен зберігати Android handles, викликати release на них або повертати view-bound ресурс через JNI. Безпечний Rust kernel може приймати обмежені owned numeric/byte snapshots і повертати bounded plain data; момент застосування результату та його generation/account/view перевіряє Android owner.

Кандидатні ризики, що вимагають runtime evidence: late thumbnail callback після destroy/rotation; старий player generation callback після заміни Surface; повторний або пропущений `release`; texture transfer race між PhotoViewer і MediaController; bitmap draw під час recycle; memory growth при швидкому scroll/seek і багаторазових frame requests.

## Що ще треба виміряти

- На фізичному ARM64 пристрої: повторювані відкриття/закриття, rotation, PiP, Surface recreation, background/foreground, lock-screen та cancellation у media stress matrix.
- Зняти Java/Kotlin allocation і PSS/native heap разом із frame timing під довгим scroll/playback, записати точний APK SHA/build ID і device API/page size.
- Додати або запустити instrumentation із barrier-controlled callbacks для stale bitmap і Surface generations; зафіксувати orphan/release counts, crashes, leaked surfaces і чи може bitmap бути намальований після recycle.
- Звірити сценарії з G05, G08, C09, J06 і наявними Media3/Android smoke suites. Статичний огляд тут не доводить відсутність leaks, double release або race.
