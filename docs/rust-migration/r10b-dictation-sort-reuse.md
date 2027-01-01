# R10b: reuse the qualified voice dust sort in DictationRebuild

DictationRebuild.sortByD used the same stable boxed Integer index sort by
Float.compare as the two VoiceFieldOverlay sites. It now calls the shared
VoiceDustTripletSort.sort with the same ordinary Java primitive sort and
QA-only optional Rust for counts 512..4096. Only that method and its imports,
plus the shared helper's narrow public access, change. No new JNI/ABI symbol,
no alteration to actual sampling, dust RNG, layout, reveal timing or text.

`Tools/rust-migration/r10b-dictation-sort-reuse/run.sh` asserts original
DictationRebuild.sample body is byte-for-byte unchanged, extracts exact
original sortByD and current actual caller, compiles against the current
shared helper and actual production native bridge. 2,091,240 raw-bit
sort/payload/unused tail comparisons passed **each** without native and
with linked native, including QA flag false/true, 0..4097 counts, NaN,
infinities, signed zero and arbitrary float payloads.

Use R10's actual helper performance receipt; no new speed estimate or
physical-device claim. Existing common JNI fallback and ABI gates retained.
