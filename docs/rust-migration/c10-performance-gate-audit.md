# C10 — аудит performance scoreboard gate

Статус: **NOT SCORED / NOT SATISFIED**. Scoreboard наразі є шаблоном; підтверджених device результатів або підстав для performance claim немає.

## Критерій backlog і залежності

`YUMIGRAM_RUST_BACKLOG.tsv` вимагає у C10 фінальний scoreboard з AB/BA порівняннями проти frozen baseline, оцінкою confidence/noise та без непідтверджених тверджень. Залежності — C07, C08, C09 і J09. Отже, цей аудит не може закрити C10 сам: потрібні прийнятні bridge, Orbit/Profile і media/idle receipts, а також release acceptance cross-check.

## Числові критерії C01

У `PERFORMANCE.md` наведені цільові критерії першої хвилі; до baseline перевірки й погодження це початкові бюджети, а не виміряні або автоматично затверджені пороги:

- обраний підтверджений hotpath: щонайменше **15% кращий p95 end-to-end latency** або підтверджене зниження jank;
- інші сценарії не мають регресувати понад статистичний шум;
- початкові бюджети: p95 startup/frame/interaction **до +3%**, peak PSS **до +5%**, APK **до +3%**, battery **до +5%** у погоджених сценаріях;
- функціональна parity обов'язкова повністю — tolerance на втрату parity немає;
- за непевної статистики Rust backend не вмикається default.

C01 також вимагає порівнювати baseline/candidate на тому самому фізичному пристрої та release-like налаштуванні, парним AB/BA порядком, із роздільними evidence classes і сирими даними. Мінімум — 10 cold-start повторів на варіант і 20 повторюваних UI ітерацій для первинної оцінки; шумні сценарії — 30–50. Зберігати валідні sample count, розкид або confidence interval, warmup, thermal/battery/CPU drift і invalidated runs.

## Що scoreboard уже визначає

`performance-scoreboard.md` містить row receipt, поділ на kernel / bridge-inclusive / whole-app / host-only, заборону змішувати ці категорії та вимогу покривати застосовні B01–B14 сценарії. Шаблон просить exact commit/tree та APK SHA обох варіантів, device/API/ABI/flavor/refresh rate, build/toolchain, thermal/power/network/cache, fixture+seed, parity digest, repeats/order, raw sample path+hash, percentiles, variance і конкретний висновок проти C01.

Це лише структура прийому результатів. Сам файл вказує, що кожен scoreboard result зараз `MISSING`.

## Відсутні receipts

- **C07:** немає виміряного batch bridge; окремі kernel, snapshot/conversion, JNI, validation, allocation/GC та bridge-inclusive/UI результати не зібрані.
- **C08:** є capture recipe, але немає фізичного пристрою, Perfetto traces, frame samples чи AB/BA receipts для Orbit/Profile.
- **C09:** є media capture checklist; немає device receipts/raw traces для playback stalls, PSS/heap/RSS/GC, battery та idle/background сценаріїв.
- **C01/C02/C04/C05:** протокол/benchmark setup і сценарні плани не є результатами. У scoreboard зафіксовано відсутність зібраного benchmark module run, підтвердженої baseline/candidate APK пари, raw device samples та C04 device trace.
- **J09:** release acceptance scaffold не містить підтвердження всіх необхідних gate proofs; його аудит указує на відсутні cross-gate свідчення. C10 має посилатися на фінальну актуальну перевірку J09 перед закриттям.
- Для будь-якого сценарію відсутні/неповні точні variant identities, paired raw samples із хешами, валідні повтори/confidence, parity receipt, receipt reviewer/date та явна перевірка шуму/регресій.

## Gate перед заповненням і closeout

1. Заморозити й ідентифікувати baseline та candidate (commit/tree, APK SHA, build profile); погодити наявність/версію порогів після baseline перевірки.
2. Закрити parity, fallback та конкретний bridge gate до включення C07 результатів; зберегти raw reports окремо для kernel, bridge-inclusive і whole-app.
3. Виконати C08 і C09 на тій самій конфігурації, з потрібними повтореннями, traces/CSV та invalidation reasons; не переносити host-only або synthetic results у device клас.
4. Заповнювати лише рядки з відтворюваними receipt і сирими artifacts; для незібраних полів явно лишати `MISSING`, а не виводити оцінки з плану чи коду.
5. Перевірити сценарне покриття C01 B01–B14, повну parity, acceptance threshold і регресії понад noise; повторно звірити J09. Якщо дані не проходять поріг або лишаються статистично невизначеними — не робити gain/default рекомендацію.

До проходження цих кроків C10 не має score, загального відсотка покращення або рекомендації ввімкнути Rust backend за замовчуванням.
