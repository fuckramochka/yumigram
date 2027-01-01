# Performance benchmark protocol (C01)

Статус: протокол визначено; жодного нового виміру цим документом не заявлено.

## Порівнюваність

- Порівнювати baseline і candidate на тому самому фізичному пристрої, Android build, refresh rate, temperature range, CPU/governor conditions, battery state, network fixture, synthetic dataset, профілі компіляції та cache state. Емулятор і телефон — окремі серії.
- Основний профіль — release-like, без debugger, окремий benchmark APK і лише синтетичний тестовий акаунт. Не використовувати реальні приватні повідомлення чи медіа.
- Записати в кожен звіт: commit SHA/tree, APK SHA-256, пристрій/model/RAM, Android/API, ABI/flavor, фактичну частоту екрана з trace, power/thermal умови, build profile, dataset seed/size, network profile, метод, одиниці й sample count.
- Потрібна матриця: фізичний low/mid ARM64; додатковий 90/120Hz ARM64; окремі emulator smoke для API 24 і старшої підтримуваної версії та 16KB page-size. Не змішувати результати між пристроями. Охопити підтримувані ABI/flavors, dark/light, чотири мови, RTL, великий шрифт, reduced motion та orientation.

## Навантаження

Використовувати відтворювані seeded fixtures: списки 100/1k/10k діалогів; 1k/10k/50k треків; довгі чати, складений/розкладений Unicode та emoji; локальні медіа різних розмірів; 1 і кілька тестових акаунтів. Мережеві прогони використовують offline/slow/delay/reconnect локальні контрольовані fixtures. Не генерувати реальні RPC або повідомлення для досягнення обсягу.

## Метрики та сценарії

Знімати B01–B14 з Masterplan: startup (first frame/fully drawn, p50/p95, PSS); 10k list scroll (frame p50/p95/p99, missed deadlines/jank); довга історія/search/back (latency, jank, GC, allocations); Profile V2 та Orbit gesture replay (touch-to-frame, CPU/GPU, render/settling); music search/sort (worker і end-to-end latency, UI stall, memory); 30-хв playback (underruns/stalls/CPU/PSS); voice/round video (first decoded frame, stalls, fatal/ANR); background 10/20/30/60 хв (delivery, delay, battery); account switching/logout; settings import/upgrade; mixed 60-хв soak; 24h idle; plugin ABI/callbacks. Для кожного сценарію зберігати точний маршрут і fixture.

Вимірювати actual frame pacing та refresh rate з trace. Номінальні бюджети 60/90/120Hz: 16.67/11.11/8.33 ms. Середній FPS не заміняє missed deadlines, p95/p99 і тривалість UI stalls. Playback успішний лише після першого декодованого кадру/зразка, де це застосовно.

## Повтори та звіт

- Окремо позначати warmup. Мінімум 10 cold-start повторів для кожного варіанта і 20 повторюваних UI ітерацій для первинної оцінки. Шумні сценарії — 30–50; публікувати розкид або confidence interval і кількість валідних вибірок.
- Застосовувати чергування AB/BA на парному пристрої з тим самим профілем і cache state. Записувати thermal/battery/CPU drift; при значущому drift серію повторити та позначити попередню як invalidated, не стирати її.
- Окремі CSV: kernel microbenchmark, повна вартість bridge (conversion/allocation/JNI/GC) і whole-app сценарій. Одиниці ms/bytes/J, назви колонок, seed, commit, APK digest та сирі samples мають бути в репозиторному звіті.
- Не порівнювати debug з release, не пропускати loader/animation, не міняти гілку/датасет і не підганяти сценарій. Host results — лише окремий клас evidence; вони не заміняють device benchmark.

## Критерії читання результатів

Ціль першої хвилі, ще не підтверджений результат: щонайменше 15% поліпшення p95 end-to-end latency або помітне зниження jank на обраному підтвердженому hotpath; інші сценарії — без погіршення поза шумом. Початкові регресійні бюджети для перевірки на baseline: p95 startup/frame/interaction до +3%, peak PSS до +5%, APK до +3%, battery до +5% у погоджених сценаріях. За непевної статистики backend не стає default; parity не має допустимого відсотка втрат. Спершу зафіксувати baseline і погодити допуски до реалізації.

Історичні host-значення з Masterplan для MusicLibraryFilter/LRC не є T32 mobile evidence і не мають потрапляти у scoreboard як результати цієї міграції.

## Що потрібно додати наступним

C02: окремий Macrobenchmark module із cold/warm/hot startup і frame capture. C03: seeded synthetic fixture generator. C04/C05: baseline traces зі станом пристрою та APK SHA.
