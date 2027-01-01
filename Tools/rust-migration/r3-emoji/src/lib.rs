//! Host differential harness uses the exact candidate kernel that can be
//! linked by the optional production QA selector; no duplicate parser.
#[path="../../../../TMessagesProj/jni/yumi-core/src/emoji.rs"]
mod candidate;
pub use candidate::{parse, Range, Parsed, project_wire, INPUT_MAX, TABLE_MAX, WIRE_MAGIC};
