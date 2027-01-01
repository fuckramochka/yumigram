# C05 — baseline mixed-flow trace plan

**Статус:** сценарії та форма збору підготовлені. Фізичні trace, PSS/GC/jank та інші числові результати ще не зібрані. Не трактувати цей файл як benchmark report із вимірюваннями.

## Умови до запуску

- Дотриматися `docs/rust-migration/PERFORMANCE.md`: той самий фізичний пристрій, Android build, частота, thermal/power умови, release-like variant, fixture, seed і cache state для baseline/candidate.
- Зафіксувати commit/tree, APK SHA-256, model/RAM, Android/API, ABI/flavor, фактичний refresh rate, dataset seed/size, network profile, інструмент/версію та часову мітку.
- Використовувати лише синтетичний тестовий акаунт та локальні/контрольовані медіа й мережеві fixtures. Не записувати текст чи ідентифікатори реальних повідомлень.
- Мінімум 10 cold-start повторів для startup-пов’язаних запусків, 20 UI повторів для первинного оцінювання; шумні проходи 30–50. Зберегти сирі samples, валідні/відкинуті проходи й причини invalidation.
- Записувати Perfetto/system trace разом із frame pacing, memory та GC даними; FPS середнє не заміняє frame deadline misses, p95/p99 і stalls.

## Сценарії B01–B14

| ID | Відтворювана послідовність | Основні дані для знімка | Стан |
|---|---|---|---|
| B01 | Cold, warm і hot start → придатний список чатів | first frame, fully drawn, p50/p95, PSS, trace | Очікує Macrobenchmark та пристрій |
| B02 | Прокрутити seeded список із 10k діалогів у визначеному маршруті | frame p50/p95/p99, deadline misses, jank, PSS | Очікує C03 і пристрій |
| B03 | Відкрити synthetic довгу історію → пошук → back | open/search/back latency, stalls, GC, allocations | Очікує сценарій/інструментацію |
| B04 | Profile V2/NFT: записаний 30s gesture trace | touch-to-frame, jank, CPU/GPU, render work | Очікує profile fixture і device trace |
| B05 | Yumior Depth Orbit: drag/fling/cancel/rotate replay | frame times, settling, allocations, trace | Очікує replay oracle та інструментацію |
| B06 | Music library search/sort на 1k/10k/50k tracks | worker/end-to-end latency, UI stall, memory | Очікує seeded fixture та capture |
| B07 | 30-хв playback із seek, queue, LRC, EQ | underruns/stalls, CPU, PSS, аудіо події | Очікує локальне медіа та довгий прогін |
| B08 | Voice + round video 30–60 хв із synthetic local media | перший decoded frame, stalls, fatal/ANR | Очікує media fixture та device matrix |
| B09 | Background 10/20/30/60 хв, locked screen, low-memory pass | delivery/delay, wakeups, battery, memory | Очікує opt-in контрольований пристрій |
| B10 | Перемикання акаунтів і logout/login на fixture | stale callbacks/errors, owner memory, latency | Очікує synthetic instrumentation |
| B11 | Import settings + patch; upgrade сумісним sandbox signer | duration, дані, package/signature/ABI | Очікує ізольовані тестові збірки |
| B12 | 60-хв mixed-flow soak із restart і rotation | peak/steady PSS/RSS, Java/native GC, crash/ANR, jank | **Ціль C05; вимірів немає** |
| B13 | 24h idle/notification trial | battery drain, wakeups, delivery/reliability | Окрема довга контрольована серія |
| B14 | Synthetic plugin smoke + callbacks | ABI/behavior, exception classes, latency | Очікує дозволений synthetic plugin fixture |

Для B12 перед стартом зафіксувати точний розклад дій і таймінг, щоб baseline/candidate виконували однаковий потік. Мінімальний запис кожного кроку: `timestamp`, `action_id`, fixture id, duration, outcome/error class, foreground/background, rotation/restart marker. Не писати приватний текст.

## Форма одного фактичного прогону

```text
run_id:
scenario_id: B__
variant: baseline | candidate
commit_sha/tree:
apk_sha256:
device/model/RAM:
android/API/ABI/flavor:
refresh_rate_observed_hz:
power/thermal/network/cache:
fixture_id/seed/size:
tool_versions:
start/end UTC:
iterations_total/valid/invalidated:
invalidation_reasons:
trace_path + trace_sha256:
raw_samples_csv + sha256:
metrics + units:
notes / known instrumentation gaps:
```

## Потрібні метрики пам’яті та стабільності

На початку/кінці кожного B12 інтервалу і після контрольних lifecycle подій знімати PSS/RSS та native/Java heap у тому самому інструменті; зберігати часовий ряд і peak, а не лише фінальне число. Позначати GC counts/duration, stalls, ANR/crash, surface/player restart і втрачені callbacks. Якщо джерело метрики відсутнє — лишити поле `MISSING`, не виводити його з непрямої ознаки.

## Фактичний стан зараз

- C01 визначає порівнянність, repetitions, trace metadata та статистичні правила в `PERFORMANCE.md`.
- У checkout немає підтвердженого physical-device C05 trace, raw samples, конкретного APK digest для прогону чи PSS/GC/jank звіту.
- C03 seeded generator і C02 Macrobenchmark setup — передумови для частини вимірювань; наявність готового device/toolchain треба перевірити перед запуском.
- Цей документ є capture plan/template для C05, а не завершенням DoD backlog C05. Після збирання даних додати raw artifacts/summary і перевірити той самий сценарій на baseline/candidate.
