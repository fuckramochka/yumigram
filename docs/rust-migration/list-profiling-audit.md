# F03 — аудит профілювання списків

Стан: статичний аудит джерел поточного checkout. Фізичного trace для списку діалогів не знято; наведені нижче місця — кандидати, не доведені bottlenecks.

## Де міряти

- `TMessagesProj/src/main/java/org/telegram/messenger/MessagesController.java:20826` — `sortDialogs()`. Метод очищує та перебудовує кілька похідних списків, проходить `allDialogs`, за наявності фільтрів сортує та повторно проходить їх. Вартість треба міряти на реальному trigger і синтетичних розмірах, розділивши фільтри/папки/community.
- `TMessagesProj/src/main/java/org/telegram/ui/DialogsActivity.java` — власник екрана списку. Знайти конкретний adapter path та окремо виміряти побудову/оновлення rows, diff/notify і layout; не приписувати весь frame час `sortDialogs()`.
- `TMessagesProj/src/main/java/org/telegram/ui/Cells/DialogCell.java:159` — клітинка діалогу. Bind/draw можуть включати текстові виміри, preview, unread, avatar/story та drawable state. Розкласти recycled bind, cold bind і draw; не переносити View роботу в Rust.
- `AndroidUtilities.updateVisibleRows()` (`AndroidUtilities.java:5745`) повторно викликає `adapter.onBindViewHolder` для видимих елементів. Це окремий можливий fan-out у сценаріях theme/state refresh; виміряти кількість викликів та сумарний UI time, не вважати його звичайним scroll bind.

## Наявні інструменти й межі

- У коді є `FrameMetricsOverlayView` з UI/layout/draw/RenderThread/GPU метриками та instrumentation у `WidgetStressRunner`; це не готовий dialog benchmark і не доказ витрат списку.
- `Trace.beginSection` уже використаний в інших компонентах, але пошук не встановив цільових секцій навколо `sortDialogs`, DialogsActivity adapter або DialogCell. Додавати секції треба окремим узгодженим benchmark patch, не вважати наявні traces придатними.
- `adb devices -l` у середовищі порожній (за результатом C04); benchmark module для macrobenchmark ще не створений (C02 лише план). Через це відсутні frame samples, CPU time, allocations/GC та device metadata.

## План збору

1. На одному фізичному ARM64 пристрої з зафіксованими build SHA, Hz, Android/API, температурою та refresh режимом виконати cold/warm відкриття списку, інерційний scroll, швидке повернення на top, зміну folder/filter, unread toggle, нове повідомлення та theme refresh.
2. Використати seeded fixtures із F02/C03; окремі розміри списку 100/1k/5k записів, окремо різну кількість видимих рядків. Не використовувати приватні account dumps.
3. Зібрати Perfetto/Android trace з UI thread, binder/worker, frame timeline; frame metrics, wall/CPU duration для sort/projection/bind і allocation/GC. Не робити логування на гарячому шляху поза окремим trace режимом.
4. Мінімум 10 cold та 20 warm/scroll повторів за `PERFORMANCE.md`, порядок A/B та B/A, thermal outlier rejection; зберігати сирі samples і p50/p90/p95/variance, не тільки середнє.
5. Переносити лише незалежну pure projection/geometry математику, якщо trace покаже суттєву CPU частку. RecyclerView/View, текстове layout, drawable та accessibility лишаються Android-owned.

## Висновок

Підтверджено лише складні проходи й точки збору з source. Немає виміряної вартості, baseline trace або доказу, що Rust пришвидшить список. F04 залежить від реального trace та F03; поки їх немає, Rust row projection не обґрунтована.
