//! Optional artwork blur capability of the existing Yumi ABI v1 bundle.
use yumi_core::artwork_blur::{blur, PIXELS};

/// Accepts only the actual fixed production shape. Returns zero without
/// touching memory for unsupported inputs. Caller owns one initialized,
/// appropriately aligned mutable allocation of exactly len pixels.
///
/// # Safety
/// A valid non-null pointer refers to an exclusive allocation of len u32s.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn yumi_core_artwork_blur_64x64_v1(pixels: *mut u32, len: usize) -> i32 {
    if pixels.is_null() || len != PIXELS || !pixels.is_aligned() {
        return 0;
    }
    // SAFETY: caller contract above, validated by the JNI owner.
    let pixels: &mut [u32; PIXELS] = unsafe { &mut *pixels.cast() };
    blur(pixels);
    1
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn guarded_ffi_does_not_mutate_or_read_rejected_input() {
        let mut pixels = [0x327f6b4du32; PIXELS];
        let before = pixels;
        assert_eq!(unsafe { yumi_core_artwork_blur_64x64_v1(std::ptr::null_mut(), PIXELS) }, 0);
        assert_eq!(unsafe { yumi_core_artwork_blur_64x64_v1(pixels.as_mut_ptr(), PIXELS - 1) }, 0);
        assert_eq!(unsafe { yumi_core_artwork_blur_64x64_v1(pixels.as_mut_ptr(), PIXELS + 1) }, 0);
        let misaligned = pixels.as_mut_ptr().cast::<u8>().wrapping_add(1).cast::<u32>();
        assert_eq!(unsafe { yumi_core_artwork_blur_64x64_v1(misaligned, PIXELS) }, 0);
        assert_eq!(pixels, before);
        assert_eq!(unsafe { yumi_core_artwork_blur_64x64_v1(pixels.as_mut_ptr(), PIXELS) }, 1);
        assert!(pixels.iter().all(|&p| p == 0xff7f6b4d));
    }
}
