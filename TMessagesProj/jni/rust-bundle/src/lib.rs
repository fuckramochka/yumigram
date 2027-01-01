//! The Rust part of libtmessages as one static library. Linking the crates here puts
//! their `#[no_mangle]` C APIs (tlottie_*, tinyasr_* with tinylid_*, mt_*, twc_*, prisma_*, yumi_core_*, and Wallet Engine's UniFFI scaffolding)
//! into the archive, with a single copy of the standard library under all of them.

extern crate gram_wallet;
extern crate libprisma;
extern crate mtproto_engine_ffi;
extern crate tinyasr;
extern crate tlottie;
extern crate twidget_client;

extern crate yumi_core;
mod yumi_bridge;
mod yumi_artwork_bridge;
mod emoji_bridge;
mod yumi_yumior_bridge;
mod style_runs_bridge;
mod yumi_round_inset_bridge;
mod dialog_sort_bridge;
mod yumi_sticker_boundary_bridge;
mod yumi_voice_sort_bridge;
mod yumi_avatar_i420_bridge;
