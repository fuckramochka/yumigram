# F09 — список і пошук: device QA та receipt

Статус: **не виконано**. Це план і шаблон запису; пристрою немає (`adb devices -l`: порожній список). Жоден сценарій нижче не позначений пройденим.

## Передумови

- F05: інтегрований adapter ще не підтверджений. До його появи тестувати лише legacy screen і окремо запускати crate-кандидати; не називати це Rust end-to-end QA.
- F07: isolated UTF-16 helper має 3 crate tests, але повна span/entity policy та Java differential oracle не закриті.
- F08: isolated bounded per-account search index має 4 crate tests; Unicode/locale, UTF-16 highlight, account generation/slot reuse, ranking і capacity ще не підтверджені. Не підключати до production у межах цього QA.
- F03: немає trace з цільового пристрою. C02 Macrobenchmark module лише описаний, не зібраний.
- Потрібні точний APK SHA/build ID, baseline/candidate backend flags, seeded synthetic dialogs fixture, затверджений device matrix із J03 та відтворювані Java oracle outputs. Використовувати синтетичні дані, без акаунта користувача.

## Матриця сценаріїв

| ID | Сценарій | Перевірка | Evidence у receipt |
|---|---|---|---|
| F09-01 | Великий список, scroll і швидкі fling | row identity/order, pinned/unread/folder/topic semantics, frame/jank trace | screen trace + fixture SHA + frame samples |
| F09-02 | Query typing, backspace, clear, empty result | debounce/cancel, latest query wins, result order тотожний oracle | query sequence, expected/actual stable IDs, elapsed samples |
| F09-03 | Unicode/RTL/emoji/combining | match behavior, UTF-16 highlight bounds, no split/crash; звірити з Java oracle | input fixture IDs, UTF-16 offsets and rendered screenshot |
| F09-04 | Два account partitions та швидке перемикання | жодного cross-account result; stale callback після switch/logout не застосовується | synthetic owner/generation sequence + accepted/rejected callbacks |
| F09-05 | Capacity/eviction під навантаженням | bounded memory; стабільні IDs після eviction; жодного пропущеного актуального update | configured capacity, insert/remove order, PSS samples, result IDs |
| F09-06 | Відкрити чат з result після reorder/update | click maps до stable source ID, не adapter position; актуальна дія | source ID, adapter position, opened target ID |
| F09-07 | Rotate, background/foreground, dismiss під час запиту | немає stale UI update/leak/crash; generation invalidation | lifecycle event log, callback generation, heap/leak evidence |
| F09-08 | Themes, RTL locale, font scale/accessibility | видимі labels, hit targets, highlight, TalkBack semantics не змінені | locale/theme/font config, screenshots, accessibility notes |

Для кожного сценарію спершу прогнати legacy baseline, потім candidate з однаковим APK basis, synthetic input і станом. Випадковий порядок A/B або BA записати наперед; будь-яка помилка parity означає stop для цього сценарію, не маскувати середнім performance результатом.

## Заповнюваний run receipt

```yaml
run_id: TODO
date_utc: TODO
ticket: F09
head: TODO
apk_sha256: TODO
build_variant: TODO
device_model: TODO
android_api: TODO
abi: TODO
refresh_rate_hz: TODO
locale_theme_font_scale: TODO
backend_and_flags: TODO
fixture_generator_seed_and_sha256: TODO
java_oracle_revision_and_output_sha256: TODO
scenario_id: TODO
order: baseline_then_candidate_or_candidate_then_baseline
iterations: TODO
raw_results_path: TODO
parity: pass_fail_not_run
frame_or_latency_summary: TODO
memory_pss_summary: TODO
owner_generation_checks: TODO
screenshots_or_trace_paths: TODO
command_exit_codes: TODO
known_deviations: TODO
reviewer: TODO
```

Кожний результат лишається `NOT RUN`, доки receipt не має exact APK/fixture/commands і фактичних output-файлів. Прийняття F09 потребує успішних усіх застосовних сценаріїв на фізичному пристрої та окремого parity review. Наявні crate unit tests — додаткове isolated evidence, не заміна device QA.
