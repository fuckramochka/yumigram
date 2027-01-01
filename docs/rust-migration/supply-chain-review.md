# I03 — supply-chain і signing review (публічні метадані)

**Стан:** попередній статичний огляд; не є аудитом криптографії, release secret store чи історії витоків. Перевірений checkout: `optimization`, HEAD `c350160e9194215f36eabc895b7c34a916b4791c`.

## Що перевірено

- `TMessagesProj/jni/rust-bundle/Cargo.lock` існує; агрегатор і Rust toolchain фіксують версію компілятора та залежності. Окремий `gram-wallet` має власний toolchain і lock context. Це дає відтворювані координати, але саме по собі не доводить походження всіх gitlink/prebuilt артефактів чи відтворюваність APK.
- Поточний working-tree lockfile snapshot (SHA-256; untracked migration locks are candidate-only) був звірений із B02 root map:

  | Cargo root | Relationship | Lockfile SHA-256 |
  |---|---|---|
  | `TMessagesProj/jni/rust-bundle` | Production staticlib root | `fbae7dad8c34924b6170740ab91ae9f8cbd8c2aaf5a0921ec42fbede3bf34325` |
  | `TMessagesProj/jni/gram-wallet` | Bundle member crate | `18d799b1ba71ecd615706c262de533b260b6f5279f285b7316e192ed0351ab1b` |
  | `TMessagesProj/jni/twidget/rust` | Separate production widget root | `6c6957955ce43ea9fea1662c1fe28dd8b06058f9ad0aea15a6f6ea2b2694a72b` |
  | `TMessagesProj/jni/twidget/client` | Bundle member crate | `76d12f52f2d5954b794159038bec3ba9026f0f8d602206778e4d7915a91f9e4c` |
  | `TMessagesProj/jni/yumi-core` | Untracked migration candidate | `77b5625d9d633e39803e183637d91742d587accdb85eda5ba4fca338cab116dd` |
  | `TMessagesProj/jni/yumi-search-index` | Untracked migration candidate | `ee83b65a5c1e5f7834d72a2df2aed2e68f9aec787dccc3bb9d7ae60c4e95f836` |
  | `Tools/rust-migration/f07-text` | Untracked migration candidate | `e1721e2477fc1857d84f2839383462c691086eed9eae5cfbd605dd81529d636f` |
  | `Tools/rust-migration/i05-reducer` | Untracked migration candidate | `b1946be09450c6d14a64d38c13ac910798b7ecdcf83e3f4d3dc86f43985e0faa` |

  These hashes identify only the lockfile bytes in this checkout. They do not prove that an APK/build consumed them, that the lockfiles are approved, or that gitlink/prebuilt/license provenance is complete. Production versus candidate classification comes from the checked-in build-graph crosswalk in `b02-lock-root-relationship-map.md`.
- `.gitmodules` перелічує зовнішні джерела; верхній tree пінить gitlink revisions. Потрібно перевіряти кожен gitlink проти доступного remote й ліцензійних повідомлень окремим процесом.
- Workflow-и використовують GitHub-provided token та Actions secrets через CI. Перегляд лише workflow YAML не підтверджує repository/environment permissions, доступ користувачів, retention або ротацію секретів.
- Репозиторна Gradle-конфігурація містить credential-подібні signing settings у відстежуваному файлі. Значення навмисно не повторюються тут. Їхня наявність потребує окремого security triage власником: встановити, чи є це лише тестове значення, де ще використовувалось, і чи мало воно доступ до release artifact. Цей огляд не читав keystore/key-файли й не перевіряв приватні значення.
- Не знайдено достатнього доказу, що для Rust/Gradle dependency graph у CI є повний license/SBOM report, dependency vulnerability gate, підписані provenance attestations або верифікація build reproducibility. Відсутність знайденого workflow-фрагмента не доводить відсутність зовнішніх GitHub settings.

## Окремий план signing/security

1. Власник репозиторію має перевірити відстежувану signing-конфігурацію і всі історичні зміни без копіювання значень у issue/report; за потреби залучити приватний security канал.
2. Через GitHub UI/API з відповідним доступом інвентаризувати Actions secrets, environments, branch protections і доступ до release jobs; записувати лише імена/стани політик, не значення.
3. Визначити, чи будь-який signing credential був придатний для release signing. Якщо так — окремий погоджений incident/rotation план, який зберігає upgrade certificate policy; не змінювати сертифікат і не переписувати історію в межах Rust-порту.
4. Додати release gate на відсутність signing-матеріалу в tracked config, перевірку signer certificate fingerprint, контроль доступу release workflow та фіксацію точного APK digest.
5. Підготувати SBOM і license/provenance inventory для Cargo, Gradle, gitlinks та prebuilt native artifacts; зафіксувати hash джерел, версійні pins, ліцензії/NOTICE і результати vulnerability scan. Встановити policy для нових залежностей і оновлень.
6. Перевірити reproducible-build recipe та attestation у CI на точному артефакті. Це не можна підтвердити без доступного baseline APK і повного toolchain.

## Межі доказів

Це огляд tracked metadata та конфігураційних шляхів. Тут не перевіряли значення секретів, keystore, GitHub account settings, remote registry state, підпис APK, повну історію артефактів або ліцензійний статус кожної залежності. I03 лишається **частково виконаною** до приватного власницького review та SBOM/provenance evidence.
