# C07 — додаткові поля bridge receipt

Статус: **шаблон полів; вимірів немає**. Узгоджено з `adr/ffi.md` (A06), `bridge-cost-plan.md` (C07) і `PERFORMANCE.md` (C01). Receipt заповнювати лише після конкретного slice/ABI та paired device run.

## Ідентичність та відтворюваність

```text
slice_id / contract_revision / abi_version / capability_group:
baseline_commit_tree / candidate_commit_tree:
baseline_apk_sha256 / candidate_apk_sha256:
device_model_ram / android_build_api / abi_flavor / page_size / observed_refresh_hz:
build_profile / compiler_ndk_cmake_benchmark_versions:
fixture_id_seed / item_count / input_bytes / expected_output_digest:
run_order_AB_BA / warmup_count / total_valid_invalidated_samples:
thermal_power_cache_state / invalidation_reasons:
raw_samples_paths_and_sha256:
```

Якщо async candidate з'явиться у конкретному slice, додати `owner_id`, generation, request/load token і stale/canceled result counts; не записувати приватний payload чи account identity.

## Batch і bridge cost

```text
batch_count_per_user_operation:
items_per_batch_p50_p95_max:
input_bytes_per_batch_p50_p95_max:
output_bytes_per_batch_p50_p95_max:
java_snapshot_conversion_in_ms_p50_p95_p99:
encoding_or_packing_ms_p50_p95_p99 / bytes_copied:
jni_dispatch_us_p50_p95_p99 / cold_load_separate:
native_validation_us_p50_p95_p99:
rust_kernel_us_p50_p95_p99:
output_conversion_ms_p50_p95_p99 / bytes_copied:
bridge_total_ms_p50_p95_p99:
allocations_per_operation / allocated_bytes_per_operation:
GC_count_time_pauses:
UI_action_to_correct_render_ms_p50_p95_p99 / deadline_misses / UI_stall:
```

Не складати стадійні percentiles замість per-operation виміру `bridge_total`. C01 whole-app поле має включати snapshot, conversion, dispatch, result application і коректний UI результат.

## Fallback та контрактна коректність

```text
legacy_default_enabled / feature_flag_state:
handshake_abi_supported / capability_supported:
native_library_load_success:
rust_status_counts_by_code:
fallback_count_by_reason: disabled | unavailable | unsupported_abi | unsupported_capability | controlled_error:
invalid_input_case_counts: null_length | negative_or_overflow | oversized | invalid_encoding | short_output:
fallback_output_parity_digest / differential_oracle_receipt:
owner_thread_cancel_stale_generation_checks_receipt:
```

Fallback counters мають розрізняти «виклик Rust не відбувся» та контрольовану помилку з безпечним legacy fallback. Не рахувати fatal abort/crash як звичайний fallback: після process-fatal помилки fallback у тому самому процесі не доведений.

## Підсумок C01

```text
baseline_vs_candidate_median_p95_p99_dispersion_or_CI:
selected_hotpath_p95_change_percent / jank_change:
other_scenario_regressions_vs_noise:
PSS_change_percent / APK_size_change_percent / battery_change_percent:
parity_pass_and_receipt:
conclusion_against_agreed_C01_thresholds:
reviewer_date:
```

Усі метрики позначати одиницями та evidence class (`bridge-inclusive` або `whole-app`). Порожні поля — `MISSING`, не оцінки. До зібраних raw samples, parity proof і парного device receipt C07 лишається **NOT MEASURED**.
