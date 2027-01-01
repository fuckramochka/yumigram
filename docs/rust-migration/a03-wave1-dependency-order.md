# A03 — порядок залежностей для першого production slice

Статичний crosswalk A03/A06/B05/A07/D06/J05. Це порядок закриття gates, не вибір цільового slice і не дозвіл вмикати Rust backend.

## Порядок

1. **Назвати slice і шлях виклику.** Зафіксувати один A02 route/feature ID, Java/Kotlin owner, legacy oracle, дані на вході й виході та lifecycle. Спершу розв'язати E05/E06 target ambiguity; не використовувати ProfileGiftOrbit geometry як доказ для іншого Yumior surface.
2. **Заморозити oracle й корпус.** Зберегти початкове Java джерело/команду/fixture hashes та очікувані результати. Для music D06 потрібні спільні Java/Rust inputs; теперішній Java `tied` fixture використовує `ALL`, тож не перевіряє artist sort. Додати same-input category/tie/Unicode/bounds cases до differential contract до інтеграції.
3. **Затвердити межі та помилки.** За A03 залишити Android UI, effects, owner/generation і fallback у Java/Kotlin facade. Для обраного slice A06 має визначити fixed-width layout, encoding, batch bounds, ownership/lifetime, status mapping і recoverable failure semantics. Обмежити fallback pure/idempotent input; `panic=abort`/native fault не повертаються як звичайний fallback.
4. **Завершити B05 no-op handshake.** Зафіксувати version/minor, struct-size compatibility, status numbers, capability bits, output-on-error і unsupported invariant. Вибрати internal JNI wrapper або direct export; простежити символ через Rust bundle, objcopy allowlist, CMake та фінальну `.so` visibility. B05 pass засвідчує лише capability/link boundary, не feature parity.
5. **Додати slice-specific A07 selector.** Лише після затверджених A06/B05 контрактів визначити flag owner, capability mapping, eligibility/bounds, request+owner token, atomic output acceptance і fallback на той самий immutable snapshot. Legacy лишається default. Не вважати локальні controller tokens загальним account-generation контрактом.
6. **Підтвердити parity до вимірювання.** Виконати source-bound differential і негативні межові/lifecycle cases на спільному корпусі; звірити IDs/order/group/content та UI click identity там, де це входить у slice. J05 вимагає повні D05 correctness/lifecycle receipts, а не лише Rust unit pass.
7. **Виміряти цілісний шлях.** На однакових release-like APK/device/fixture виміряти kernel окремо від conversion/bridge і user-visible end-to-end сценарію. C01/C06/C07 мають заздалегідь фіксувати paired-run, warmup/cache, denominator, thresholds, allocations/GC і regression rules. Не вмикати default при відсутності виграшу чи регресії.
8. **Зібрати independent J05 gate.** Один candidate APK SHA для build, parity, device smoke, performance й rollback receipts; зафіксувати ABI/package/signer/toolchain/device. Лише всі PASS дозволяють розглядати selector rollout; цей документ такого approval не надає.

## Поточний стан

- A03/A06 — запропоновані ADR; source crosswalk уточнив, що спільний ABI/JNI facade не реалізований.
- B05 — handshake NOT STARTED; ABI поля та export model не затверджені.
- A07 — selector лише proposal; flag/capability/owner/fallback не підключені.
- D06 — Rust index ізольований; Java oracle не запускався і same-input differential відсутній.
- J05 — NOT RUN / NOT SATISFIED; candidate APK, instrumentation, device і paired measurement receipts відсутні.

Отже безпечний наступний порядок: scope/oracle → slice contract → handshake/link proof → selector+facade → differential/lifecycle → bridge-inclusive measurement → independent J05. Поточні артефакти не дають підстав перескочити gate або вибрати між двома різними orbit targets.
