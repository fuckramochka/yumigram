# F03 — профіль списку: readiness

**Статус:** план збору готовий; профіль і bottleneck не виміряні.

## Точки виміру

- `MessagesController.sortDialogs()` — CPU duration, input count, число проходів/сортувань і алокації. Вимірювати лише разом з конкретним trigger: folder/filter, unread, нове повідомлення або refresh.
- `DialogsActivity` adapter — projection, diff/notify, layout окремими ділянками. Не зараховувати весь frame до `sortDialogs()`.
- `DialogCell` — окремо recycled bind, cold bind і draw; View, текст, avatar/drawable та accessibility залишаються Android роботою.
- `AndroidUtilities.updateVisibleRows()` — окремо лічильник повторних bind і сумарний UI-thread time під час theme/state refresh.

## Відтворюваний збір

1. Зафіксувати baseline commit/tree, APK SHA-256, variant/ABI, пристрій/API, реальну refresh rate, build profile, dataset seed/count, температурний діапазон, батарею та cache state. Використовувати лише C03/F02 synthetic дані; розмірні набори 100/1k/5k — окремо.
2. Один ARM64 пристрій, release-like APK без debugger. Записати cold open, warm open, inertial scroll, return-to-top, folder/filter, unread/new-message update і theme refresh як окремі сценарії. Перед кожним серіалом відновлювати однаковий fixture/cache стан.
3. Після підключення пристрою перевірити підтримку Perfetto на ньому, записати system trace з UI thread, frame timeline, scheduler та binder/worker activity; окремим benchmark trace додати узгоджені custom sections навколо sort/projection/bind. Наявні frame overlay та сторонні `Trace` секції не є цим trace.
4. Для кожного сценарію зберегти сирий trace, APK/device metadata, fixture hash, лічильники викликів і frame samples. За C01 зробити щонайменше 10 cold та 20 warm/scroll повторів; повідомити p50/p90/p95, variance і thermal exclusions. Baseline/candidate виконувати AB і BA на тій самій конфігурації.
5. Вважати candidate допустимим лише після того, як trace покаже значущу CPU частку в pure projection. Наявні дані не обґрунтовують Rust перенос.

## Немає доказів

- Macrobenchmark module поки лише описаний у C02; target variant DSL не перевірений.
- `adb devices -l` порожній. На host немає `java`, Gradle, `perfetto` чи `simpleperf`; Android tools через підключений пристрій не доступні.
- Немає точного APK, device trace, raw samples, fixture-bound results, frame/CPU/allocation breakdown, thermal log або baseline receipt.
- Custom trace sections навколо цільових спискових шляхів відсутні; їх треба додати окремим узгодженим benchmark patch, тоді як поточне source-only дерево лишається незміненим.

**Висновок:** F03 дає план збору, але не доводить bottleneck. F04 row projection і будь-яке перенесення залишаються необґрунтованими до trace та differential oracle.
