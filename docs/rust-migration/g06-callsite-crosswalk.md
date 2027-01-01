# G06 — Android call-site crosswalk

Статичне доповнення до `surface-memory-ownership.md`; це індекс конкретних owner call sites, не доказ runtime-відсутності витоків чи race. Номери рядків наведені для поточного дерева `optimization`.

| Owner / шлях | Call site | Що видно в коді | Чого не доводить |
|---|---|---|---|
| `VideoPlayer` | `TMessagesProj/src/main/java/org/telegram/ui/Components/VideoPlayer.java:1465-1482` | `releasePlayer` збільшує preparation generation, викликає ExoPlayer/audio release і очищає player поля. | Не перевіряє пізні callbacks на пристрої і не скидає у цьому фрагменті `textureView`, `surfaceView`, `surface`. |
| `VideoPlayer` | той самий файл `:1530-1560` | Setter-и зберігають View/Surface посилання та передають їх у player; null теж є явним від'єднанням через setter. | Немає доказу повного detach у всіх caller lifecycle шляхах. |
| `MediaController` | `TMessagesProj/src/main/java/org/telegram/messenger/MediaController.java:3636-3646` | При активному PhotoViewer injection делегат передає SurfaceTexture та повертає `true`; інакше — `false`. | Не визначає тривалість передачі чи власника після callback. |
| `PhotoViewer` | `TMessagesProj/src/main/java/org/telegram/ui/PhotoViewer.java:11112-11133` | Закриває PiP session, зберігає позицію, скасовує UI runnable-и, звільняє та зануляє VideoPlayer. | Сам release player не є доказом звільнення/від'єднання кожного surface на кожному шляху. |
| `TimelineView.VideoThumbsLoader` | `TMessagesProj/src/main/java/org/telegram/ui/Stories/recorder/TimelineView.java:3166-3235` | Worker отримує/масштабує frame, recycle-ить вихідний bitmap; UI admission додає frame до loader-а або recycle-ить stale/closed result; destroy закриває detail frames, скасовує runnable, очищає frames і release-ить retriever. | `destroyed` і `loading` не є generation token для кожного запиту; між worker і UI все ще потрібна runtime перевірка порядку callback-ів. |
| `MediaController` photo edit path | `TMessagesProj/src/main/java/org/telegram/messenger/MediaController.java:940-994` | Crop/rotate/composition створюють і recycle-ять проміжні bitmap; фінальні тимчасові `b`/paint bitmap recycle-яться після використання. | Catch/error/null paths та конкурентний draw не проаудитовані цим вузьким фрагментом. |

## Gate

Ці call sites обґрунтовують, що Android-side власники відповідають за lifecycle і ручний bitmap disposal. Rust boundary лишається plain bounded data: без View, Surface, SurfaceTexture, Bitmap, MediaCodec чи Android callback handles. Для G06 все ще потрібні barrier-controlled instrumentation на exact APK для: stale thumbnail callback після destroy, surface transfer/detach, повторного release та bitmap draw/recycle race; плюс native/Java heap і PSS receipts. Поточний crosswalk не змінює G06 disposition: runtime/leak gate не пройдений.

