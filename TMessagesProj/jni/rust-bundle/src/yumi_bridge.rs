//! Bounded, synchronous C ABI. The Java/C owners retain their legacy paths.
//! Never pass Java objects, callback handles, borrowed mutable state or
//! allocator-owned buffers across this boundary.
use std::{mem, ptr, slice};

const ABI_VERSION: u32 = 1;
const LRC_INPUT_MAX: usize = 256 * 1024;
const LRC_OUTPUT_MAX: usize = 4 * 1024 * 1024;
const MUSIC_ROWS_MAX: usize = 100_000;
const MUSIC_TEXT_MAX: usize = 4 * 1024 * 1024;
const MUSIC_QUERY_MAX: usize = 16 * 1024;

#[unsafe(no_mangle)]
pub extern "C" fn yumi_core_abi_version() -> u32 {
    ABI_VERSION
}

/// Pointer must be valid for the specified number of elements for this call.
/// The length/alignment checks prevent representational overflows; the caller
/// (JNI, or the documented native owner) is responsible for allocation lifetime.
unsafe fn read_slice<'a, T>(ptr: *const T, len: usize) -> Option<&'a [T]> {
    if len == 0 {
        return Some(&[]);
    }
    if ptr.is_null() || !ptr.is_aligned() ||
            len.checked_mul(mem::size_of::<T>())? > isize::MAX as usize {
        return None;
    }
    Some(unsafe { slice::from_raw_parts(ptr, len) })
}

/// The range must not alias the inputs and must be writable for the call.
unsafe fn write_slice<'a, T>(ptr: *mut T, len: usize) -> Option<&'a mut [T]> {
    if len == 0 {
        return Some(&mut []);
    }
    if ptr.is_null() || !ptr.is_aligned() ||
            len.checked_mul(mem::size_of::<T>())? > isize::MAX as usize {
        return None;
    }
    Some(unsafe { slice::from_raw_parts_mut(ptr, len) })
}

/// On success gives the caller a Rust-owned byte allocation. Caller guarantees
/// writable and non-aliasing output slots. No input pointer is retained.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn yumi_core_lrc_parse_v1(
    input: *const u8, len: usize, out: *mut *mut u8, out_len: *mut usize,
) -> i32 {
    if out.is_null() || !out.is_aligned() || out_len.is_null() || !out_len.is_aligned() {
        return -1;
    }
    unsafe {
        *out = ptr::null_mut();
        *out_len = 0;
    }
    if len > LRC_INPUT_MAX {
        return -1;
    }
    let Some(input) = (unsafe { read_slice(input, len) }) else { return -1 };
    let Some(bytes) = yumi_core::lrc::parse_wire(input, LRC_OUTPUT_MAX) else { return -1 };
    if bytes.is_empty() || bytes.len() > LRC_OUTPUT_MAX {
        return -1;
    }
    let bytes = bytes.into_boxed_slice();
    let len = bytes.len();
    let ptr = Box::into_raw(bytes) as *mut u8;
    unsafe {
        *out = ptr;
        *out_len = len;
    }
    0
}

/// # Safety
/// Call at most once with the exact pointer and length returned on success by
/// yumi_core_lrc_parse_v1. NULL/0 is allowed and ignored.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn yumi_core_free_bytes_v1(ptr: *mut u8, len: usize) {
    if !ptr.is_null() && len > 0 && len <= LRC_OUTPUT_MAX {
        drop(unsafe { Box::from_raw(ptr::slice_from_raw_parts_mut(ptr, len)) });
    }
}

/// # Safety
/// C caller owns the arrays with the lengths in the public header; the
/// output must not alias any input. Pointers are borrowed only for this call.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn yumi_core_music_project_utf16_v1(
    text: *const u16, text_len: usize, offsets: *const i32,
    count: usize, groups: *const i32, downloaded: *const u8, query: *const u16,
    query_len: usize, category: i32, selected_group: i32, out: *mut i32, out_len: usize,
) -> isize {
    if count > MUSIC_ROWS_MAX || text_len > MUSIC_TEXT_MAX || query_len > MUSIC_QUERY_MAX ||
        out_len != count * 2 {
        return -1;
    }
    let Some(text) = (unsafe { read_slice(text, text_len) }) else { return -1 };
    let Some(offsets) = (unsafe { read_slice(offsets, count + 1) }) else { return -1 };
    let Some(groups) = (unsafe { read_slice(groups, count) }) else { return -1 };
    let Some(downloaded) = (unsafe { read_slice(downloaded, count) }) else { return -1 };
    let Some(query) = (unsafe { read_slice(query, query_len) }) else { return -1 };
    let Some(out) = (unsafe { write_slice(out, out_len) }) else { return -1 };

    match yumi_core::music_index::project_utf16_v1(text, offsets, groups, downloaded,
                query, category, selected_group, out) {
        Some(written) if written <= out_len && written % 2 == 0 => written as isize,
        _ => -1,
    }
}
