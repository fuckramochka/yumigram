# B02 — Gitlinks та Cargo.lock

Стан знято у спільному checkout `optimization` (`c350160e9`). Це source inventory, без збірок, fetch/update submodules чи читання секретів.

## Gitlinks

`git ls-files -s` містить **29 gitlink entries**. `git submodule status --recursive` теж показав 29 рядків, усі з префіксом `-`: gitlink SHA записані в superproject, але робочі каталоги submodule не ініціалізовані. Отже їхні внутрішні manifests/lockfiles і віддалені refs тут не перевірені. Gitlink IDs:

| Path | SHA |
|---|---|
| `TMessagesProj/jni/mtproto-engine` | `078496fc16bb32c0a3270b6f9832ff7442c8a572` |
| `TMessagesProj/jni/td` | `022d60202e446ad1287b9fb68e687c8a0760788b` |
| `TMessagesProj/jni/tgcalls` | `ae05179aa96988d19241faa865105ed56ffae488` |
| `TMessagesProj/jni/third_party/absl` | `d9b93ccc244c39cb02fc9a3413dbeeed0ac95e70` |
| `TMessagesProj/jni/third_party/boringssl` | `3dc4b63808921e914a3fb1fa61869abc3938781b` |
| `TMessagesProj/jni/third_party/dav1d` | `6c7bee685677fd997a431302be4fea8ea4017606` |
| `TMessagesProj/jni/third_party/ffmpeg` | `97bfcd7fe358ea076d7a52b2dcd623df140bcfb6` |
| `TMessagesProj/jni/third_party/libprisma` | `4ecbce04572bfdb8245d353416b997ddb4447960` |
| `TMessagesProj/jni/third_party/libsrtp` | `cd5d177bf1fde755ddb4c7f0d9ff7693f8b49e5e` |
| `TMessagesProj/jni/third_party/libvpx` | `6df3ec34557879fff673706f4a1d9fbd0f3a6f0e` |
| `TMessagesProj/jni/third_party/libyuv` | `1e2e3a35993609da1d89ac170b907719d555f4b3` |
| `TMessagesProj/jni/third_party/openh264` | `1bca62311e447fd9c39fc93de2c4b96cd5ce971c` |
| `TMessagesProj/jni/third_party/sframe` | `6a37f061f4eda0c6594c91ecf99b5ff498c8c124` |
| `TMessagesProj/jni/third_party/sqlite` | `57520227c95396ce39ba6ecaac8d475b78dd3964` |
| `TMessagesProj/jni/third_party/wamr` | `25bd7eb63e828e4bd242cc9b38d260b4b31c6605` |
| `TMessagesProj/jni/third_party/xiph/ogg` | `be05b13e98b048f0b5a0f5fa8ce514d56db5f822` |
| `TMessagesProj/jni/third_party/xiph/opus` | `22244de5a79bd1d6d623c32e72bf1954b56235be` |
| `TMessagesProj/jni/third_party/xiph/opusfile` | `a55c164e9891a9326188b7d4d216ec9a88373739` |
| `TMessagesProj/jni/tinyasr` | `e20edf8ddb7e5b29e5565ad5bbf35b15285e59f0` |
| `TMessagesProj/jni/tlottie` | `59164037c284f877c75b9b791d2cdd098b4352a9` |
| `TMessagesProj/jni/twidget/nova-safe` | `a0d05eaabffd719627c9e7304604d60af04acb32` |
| `TMessagesProj/jni/twidget/twidget` | `fc24c4ebaf8cbdf4ffb4efa9b5ef2fbe504c11f4` |
| `TMessagesProj/jni/twidget/widget-sandbox` | `e4601ae1873e5421d46eb4020124241531460adf` |
| `TMessagesProj/jni/voip/webrtc` | `f52456fd658c01de0551d23a44ebfffe0f35c128` |
| `TMessagesProj/jni/wallet-engine` | `5c65e47cb8d68727c20d89382d0bc51292486b9a` |
| `TMessagesProj/lib/jlatexmath` | `7f5bf74af829081093b01155dbdd85acd2ee7c90` |
| `TMessagesProj_Modules/jlatexmath` | `7f5bf74af829081093b01155dbdd85acd2ee7c90` |
| `TMessagesProj_Modules/media` | `393837e1b6f2591d0fa943c176fefeb5952955ad` |
| `exteraGram` | `b4d852f48f2734a0bee1a74a0939be621612262a` |

The two jlatexmath entries intentionally point at the same SHA in the current tree; no conclusion about repository identity is inferred from that alone.

## Rust manifests and locks present in checkout

| Root | Manifest / lock | Toolchain pin | SHA-256 of lock |
|---|---|---|---|
| `TMessagesProj/jni/rust-bundle` | Cargo.toml / Cargo.lock | `rust-toolchain.toml` says 1.99.1 | `fbae7dad8c34924b6170740ab91ae9f8cbd8c2aaf5a0921ec42fbede3bf34325` |
| `TMessagesProj/jni/twidget/rust` | Cargo.toml / Cargo.lock | `rust-toolchain.toml` present | `6c6957955ce43ea9fea1662c1fe28dd8b06058f9ad0aea15a6f6ea2b2694a72b` |
| `TMessagesProj/jni/twidget/client` | Cargo.toml / Cargo.lock | `rust-toolchain.toml` present | `76d12f52f2d5954b794159038bec3ba9026f0f8d602206778e4d7915a91f9e4c` |
| `TMessagesProj/jni/gram-wallet` | Cargo.toml / Cargo.lock | `rust-toolchain.toml` says 1.96.1 | `18d799b1ba71ecd615706c262de533b260b6f5279f285b7316e192ed0351ab1b` |
| `TMessagesProj/jni/yumi-core` | Cargo.toml / Cargo.lock | no toolchain pin found at this root | `77b5625d9d633e39803e183637d91742d587accdb85eda5ba4fca338cab116dd` |
| `TMessagesProj/jni/yumi-search-index` | Cargo.toml / Cargo.lock | no toolchain pin found at this root | `ee83b65a5c1e5f7834d72a2df2aed2e68f9aec787dccc3bb9d7ae60c4e95f836` |
| `Tools/rust-migration/i05-reducer` | Cargo.toml / Cargo.lock | no toolchain pin found | `b1946be09450c6d14a64d38c13ac910798b7ecdcf83e3f4d3dc86f43985e0faa` |
| `Tools/rust-migration/f07-text` | Cargo.toml / Cargo.lock | no toolchain pin found | `e1721e2477fc1857d84f2839383462c691086eed9eae5cfbd605dd81529d636f` |

The last four roots are isolated migration candidates from the current working tree, not wired into the app's Rust bundle. Their lockfiles are local candidate artifacts and do not prove dependency approval or release provenance.

## Embedded submodule revision records

`prebuild/include/RUST_BUNDLE_COMMITS` records four ABI lines with rustc 1.99.1 and short revisions for tlottie, tinyasr, wallet-engine, mtproto-engine, twidget, widget-sandbox, and libprisma. `prebuild/include/twidget_rust/COMMITS` records four ABI lines with revisions for twidget client, twidget, widget-sandbox, and nova-safe. These are generated provenance text records; they do not establish that submodule working trees are present or that each ABI was rebuilt locally. Their abbreviated hashes match the prefixes visible in the superproject gitlinks where applicable.

## Missing proof / next gate

- Initialize/inspect submodules only in a controlled checkout and verify each checked out HEAD equals the superproject gitlink; current checkout proves only the recorded SHA and missing worktrees.
- Inventory Cargo package names, sources, checksums, and target-specific dependencies from each present lockfile; lockfile hashes above make this observation reproducible but do not certify registry availability.
- Compare recursive submodule Cargo locks after checkout with the checked-in prebuild provenance records.
- Preserve all candidate-only lockfiles separately from the production bundle lock; do not update dependencies/toolchain as part of inventory.
