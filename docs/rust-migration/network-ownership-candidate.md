# I08 — аудит network ownership candidate

Статус: source audit; новий Rust candidate не обґрунтований. Transport/session rewrite заборонено в межах цієї роботи. Перевірено поточний source tree, без запуску клієнта, engine tests або device/network сценаріїв.

## Висновок

Уже діє один MTProto session/transport owner: Rust engine. `EngineHost` — process-wide C ABI host і callback trampoline, а `ConnectionsManager` зберігає account-level request admission, DC/permanent-key ownership і caller-visible error policy. Це не порожній C++ transport, який треба переписати.

Є один малий pure seam: класифікація зміни network state, яка визначає, чи слід попросити engine скинути з’єднання. Її можна описати як pure helper для диференційних перевірок лише за наявності реального correctness defect або виміряного hotspot. Поточне джерело не доводить жодного з них, а винос predicate у Rust збільшить ABI/bridge поверхню без встановленої вигоди. Рекомендація: лишити в C++; не створювати I08 Rust slice зараз.

## Source evidence

- `TMessagesProj/jni/tgnet/EngineHost.h:22-24` прямо описує поділ: Rust несе сесії, C++ `ConnectionsManager` — queue, DC table, permanent keys та error policy. `EngineHost.h:46-70` визначає один process-wide host, session owner map і спільний network state.
- `TMessagesProj/jni/tgnet/EngineHost.cpp:61-80` перевіряє ABI та створює один engine. Якщо engine недоступний або ABI не збігається, host не створюється. `ConnectionsManagerEngine.cpp:123-132` не має резервного session backend і завершує ініціалізацію через assert.
- `EngineHost.cpp:83-98` реєструє account owner перед поверненням session і видаляє owner при destroy. `EngineHost.cpp:120-157` копіює engine event, знаходить account owner і планує обробку на мережевій черзі відповідного `ConnectionsManager`.
- `EngineHost.cpp:100-114` має малу чисту логічну умову: однакові відомі `(available, type)` ігноруються; reset потрібен при переході до доступної мережі після недоступності або при зміні типу доступної мережі. Самі записи shared state та виклики `mt_engine_set_network_available` / `mt_engine_reset_connections` — ефекти й залишаються в host.
- `ConnectionsManagerEngine.cpp:7-11` описує сесійний поділ. `tgnet/ENGINE.md:13-23` конкретизує, що engine володіє message IDs, containers, acks, salts, pings, reconnection, temporary keys/PFS та initConnection, а tgnet — request queue/admission, DC/permanent keys і result policy.
- `tgnet/ENGINE.md:36-53` і `84-88` фіксує чутливі контракти: backup-address/DoH шлях, retry/wake після sleep, Wi-Fi/mobile switch, process kill, proxy та багатокористувацькі сценарії. Це не окремі pure transport kernels.
- `YUMIGRAM_RUST_MASTERPLAN.md:367-376` (Wave 8) каже, що engine уже Rust; дозволяє лише виміряні pure transformations, queue projections, retry schedule calculations або event normalization. Вимагає зберегти account owner, DC/session mapping, callback threads, cancellation/idempotence, retry/backoff, flags і proxy; transport, crypto, wire format та auth не змінювати.

## Candidate disposition

| Seam | Pure boundary | Evidence / disposition |
|---|---|---|
| Network-change reset predicate (`EngineHost::setNetwork`) | Inputs: `networkKnown`, prior availability/type, new availability/type. Output: `ignore` / `update-only` / `update-and-reset`. | Чиста і компактна логіка на `EngineHost.cpp:100-114`. Немає профілю, що це коштує помітний час, і немає differential fixture або зафіксованої помилки. Rust-міграція не виправдана; за потреби correctness regression її можна спершу покрити локально в C++ без ABI зміни. |
| Address ordering, temp-key sharing, invokeAfter/retry gating, proxy-check/session lifecycle | Можуть мати підвирази з детермінованими обчисленнями. | У `ConnectionsManagerEngine.cpp` вони пов’язані зі станом DC/session, server constraints, persisted keys або event order. Відрив підвиразу без точного owner/generation та oracle створив би нову семантичну межу; зараз кандидат не визначено. |
| Rust MTProto transport/session engine | Не pure; вже чинний owner. | Це наявна інтеграція. Другий stack або повторна реалізація алгоритмів суперечить Wave 8 і ADR architecture. |

## Gates before any future Rust slice

1. Зафіксувати конкретний I08 symptom або profiling trace на тому самому release-like build/device; назвати end-to-end метрику і поріг, що виправдовує bridge.
2. Для pure seam спершу описати точну функцію та legacy oracle. Наприклад, network-change classifier мусить зберегти duplicate suppression, offline→online reset, available type switch reset, offline type change update без reset, і початковий unknown state. Не переносити side effects або shared state в reducer.
3. Differential fixtures мають охопити account fan-out (мережеве повідомлення приходить від кількох `ConnectionsManager`), швидкі повторні зміни/переходи, proxy, sleep/wake, session destroy/event race, cancel та generation. Перевірити callback thread і відсутність duplicate reset/event.
4. Будь-який Rust код лишається у чинному `tgrust` runtime і викликається через вузький фасад; він не створює socket/session owner, не змінює ABI без окремої потреби, не змінює wire/auth/key behavior і повертає тільки рішення/індекси.
5. Порівняти kernel, bridge-inclusive scenario і release-like network fixtures. Якщо pure C++/Java extraction вже усуває виміряний bottleneck або Rust не дає end-to-end виграшу, залишити Rust candidate вимкненим/не створювати його.
6. Перед rollout пройти Wave 8: upstream pinned crate/tests audit, authorized device flows для offline/online/quick switch/Wi-Fi/cellular/process death/resume/login/logout/media DC/network drop, перевірка retry/cancel/idempotence/proxy та незалежний security review. Не використовувати real sensitive captures.

## Limits

Це source-level ownership audit, не доказ runtime correctness чи perf. `tgnet/ENGINE.md` описує раніше перевірені emulator flows, але цей документ їх не повторював. Підтверджені тут межі та конкретні source paths; upstream drift і поведінка всіх ABI/device versions потребують окремої актуальної перевірки перед зміною engine.
