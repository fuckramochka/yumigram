// Host benchmark ONLY, never included in Android native builds.
#[path="src/lib.rs"] mod kernel;
use std::{ptr, slice, sync::OnceLock};

static TABLE: OnceLock<[bool;65536]> = OnceLock::new();
const JAVA_CHARS: &[u16] = include!(env!("EMOJI_TABLE_FILE"));

#[unsafe(no_mangle)]
pub unsafe extern "C" fn r3_emoji_benchmark_parse(text: *const u16, len: usize, initial: i32, out_len: *mut usize) -> *mut i32 {
    if out_len.is_null() || len > 65536 || (len != 0 && text.is_null()) {return ptr::null_mut();}
    let result = std::panic::catch_unwind(|| {
        let table = TABLE.get_or_init(|| {
            let mut table = [false;65536];
            for &c in JAVA_CHARS {table[c as usize]=true;}
            table
        });
        let cs = if len == 0 { &[] } else { unsafe { slice::from_raw_parts(text,len) } };
        let parsed = kernel::parse(cs,Some(initial),table);
        let mut wire = Vec::with_capacity(2+parsed.ranges.len()*5);
        wire.push(parsed.emoji_only.unwrap());
        wire.push(parsed.ranges.len() as i32);
        for r in parsed.ranges {
            wire.extend([r.start as i32,r.end as i32,r.code.len() as i32]);
            wire.extend(r.code.into_iter().map(i32::from));
        }
        wire.into_boxed_slice()
    });
    match result {
        Ok(wire) => { unsafe {*out_len=wire.len();} Box::into_raw(wire) as *mut i32 }
        Err(_) => ptr::null_mut()
    }
}
#[unsafe(no_mangle)]
pub unsafe extern "C" fn r3_emoji_benchmark_free(data: *mut i32,len: usize) {
    if !data.is_null() {
        unsafe {drop(Box::from_raw(ptr::slice_from_raw_parts_mut(data,len)));}
    }
}
