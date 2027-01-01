# C07 — аудит доказів і готовності bridge

Статус: **NOT RUN / NOT SATISFIED**. Це звірка критеріїв і доступних джерельних описів; production bridge, диференційна parity та C07 вимірювання не доведені.

## Критерій backlog

`YUMIGRAM_RUST_BACKLOG.tsv` задає C07 як залежний від C06 і D07 результат: окремо виміряти kernel, conversion, allocations, JNI, GC і весь UI; артефакт — micro+macro report. Це не можна закрити лише замірами Rust-функції або host-тестом.

## Що статично перевіряється зараз

- `docs/rust-migration/bridge-cost-plan.md` уже визначає межі Java oracle, snapshot, encoding/conversion, dispatch, native validation, Rust kernel, output conversion, end-to-end і UI outcome та шаблон receipt.
- `docs/rust-migration/adr/ffi.md` задає запропоновані batch/version/length/ownership/error правила. ADR прямо не фіксує конкретні символи чи layout і не засвідчує зібраний bridge.
- `docs/rust-migration/music-adapter-boundary.md` пропонує один snapshot batch для bounded projection, залишає Android owner, callbacks, `DiffUtil` і fallback у Java та перелічує Unicode/order/identity parity ризики.
- Backlog-залежності лишаються суттєвими: C06 має дати фактичний Java offload A/B; D07 має оформити adapter boundary після D05/D06/A07. Наявні документи описують плани й контракти, не підтверджуючи готовність цих входів.

Ці перевірки дозволяють підтвердити лише, що вимірювальна схема та кандидатна межа описані. Вони не підтверджують ABI, JNI dispatch, час виконання, Android allocation/GC або виграш.

## Відсутні докази для закриття C07

1. Вибраний slice з виконуваним Java oracle, канонічними input/output fixtures та завершеною parity (включно з негативними довжинами, null, overflow, encoding і коротким output buffer).
2. Реалізований/перевірений B05 capability handshake та один production batch bridge за конкретним, затвердженим для slice ABI; legacy залишається default.
3. Узгоджені ownership/lifetime, thread/cancel, bounds і помилкові стани; без цього timing не є безпечним порівнянням.
4. C06 baseline/candidate і D07 facade готові до порівняння; той самий маршрут та fixtures мають проходити через Java oracle і candidate.
5. Парні AB/BA виміри на одному фізичному Android пристрої з точними baseline/candidate commit і APK SHA-256, ABI/API/build, dataset seed, toolchain, sample count та raw samples.
6. Окремі записи kernel, snapshot/conversion, JNI, native validation, output conversion, allocations/GC і end-to-end/UI. Потрібні p50/p95/p99, dispersion/confidence, missed deadlines і причини відкинутих запусків; не складати stage p95 у синтетичний end-to-end p95.
7. Результат треба звірити з C01 acceptance та показати parity й відсутність регресій у погоджених сценаріях. До появи receipt число не заносити як підтверджений результат у scoreboard.

## Наступний крок

Після закриття C06 і D07 обрати один bounded projection slice, завершити Java differential oracle і конкретний ABI review, тоді реалізувати batch bridge з B05 handshake. Лише після parity/negative-input/ownership gates зібрати та порівняти baseline і candidate на одному пристрої за receipt із `bridge-cost-plan.md`. До цього C07 лишається заблокованим, а Rust backend не стає default.
