//! Bounded, optional UTF-16 emoji ABI. No Java objects, retained pointers,
//! caller callbacks, or Rust-owned allocator buffers cross this boundary.
use std::slice;
use yumi_core::emoji::{INPUT_MAX,TABLE_MAX,project_wire};

/// Pointers must be valid and non-overlapping slices for this synchronous
/// call. Bounds and alignment are checked; caller owns allocation lifetimes.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn yumi_core_emoji_parse_utf16_v1(
    input: *const u16, len: usize, membership: *const u16, membership_len: usize,
    has_counter: i32, initial: i32, out: *mut i32, out_len: usize,
) -> isize {
    if len>INPUT_MAX || membership_len>TABLE_MAX || out_len!=4+5*len ||
        !matches!(has_counter,0|1) || out.is_null() || !out.is_aligned() ||
        (len!=0 && (input.is_null() || !input.is_aligned())) ||
        (membership_len!=0 && (membership.is_null() || !membership.is_aligned())) {
        return -1;
    }
    let input=if len==0 { &[] } else {unsafe {slice::from_raw_parts(input,len)}};
    let membership=if membership_len==0 { &[] } else {unsafe {slice::from_raw_parts(membership,membership_len)}};
    let out=unsafe {slice::from_raw_parts_mut(out,out_len)};
    let counter=if has_counter!=0 {Some(initial)} else {None};
    project_wire(input,counter,membership,out).map_or(-1,|n|n as isize)
}
