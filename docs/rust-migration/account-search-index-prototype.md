# F08 — ізольований bounded search index prototype

Створено окремий pure Rust crate `TMessagesProj/jni/yumi-search-index`; він не доданий у rust-bundle чи Android build. Дані в тестах вигадані.

Модель приймає зовнішній `account: i32` і source `stable_id: i64`, індексує рядок, повертає збіги в детермінованому порядку stable ID та тримає LRU capacity окремо для кожного account key. Підтримані upsert/remove/clear. Перевірки охоплюють account isolation, capacity, доступний запис перед витісненням, zero capacity, removal і повний signed 64-bit ID.

`cargo test --manifest-path TMessagesProj/jni/yumi-search-index/Cargo.toml` пройшов: 4 unit tests. Це підтверджує лише поведінку моделі в crate, не app інтеграцію, стабільність між перезапусками чи відсутність race.

Відкриті parity питання: Java oracle для нормалізації/пошуку, locale/Unicode правила, highlight offsets (UTF-16 vs Rust UTF-8), account generation при slot reuse, relevance/UI ordering, stale update після logout та прийнятна capacity за реальними розмірами. `String::to_lowercase` тут лише prototype й не є твердженням про точну Java parity. До закриття цих пунктів crate не можна підключати до app. Реальні акаунтні дані не використовувались.
