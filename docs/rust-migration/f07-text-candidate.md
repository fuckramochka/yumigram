# F07 — ізольований UTF-16 text range candidate

Додано `Tools/rust-migration/f07-text` як окремий Rust crate, не підключений до `rust-bundle`, JNI чи production callers. Він точно реалізує лише guard/clamp для одного циклу `MessageObject.java` (приблизно 8505–8509): `length <= 0`, `offset < 0`, `offset >= text.length()` пропускаються, а кінець, що виходить за `String.length()`, обрізається. `String.length()` у Java — UTF-16 code units; helper нараховує їх з Rust `str`.

Синтетичні тести покривають ASCII межі, skip/clamp, supplementary emoji (включно з дозволеним Java індексом усередині surrogate pair) і combining mark. Джерело контракту — `TMessagesProj/src/main/java/org/telegram/messenger/MessageObject.java` біля рядків 8505–8509; інвентар і прогалини ширшої span-політики — `docs/rust-migration/text-span-oracle.md`.

Не переносились сортування entities, однакові offset, overlap, TL entity units, rendering/spans, bidi, accessibility чи text transforms. Перевірити повну функцію, що формує runs, і differential oracle перед будь-якою інтеграцією. Поки що це лише чистий helper-кандидат; продуктивність не вимірювалась.
