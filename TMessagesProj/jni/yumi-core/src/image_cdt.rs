//! Bounded histogram accumulation for the photo enhancement CDT texture.
//! The C++ owner retains the legacy float tile partition and clip/CDF logic.
//! No bitmap/GL/JNI ownership crosses the C ABI.
const TILES: usize = 4;
const BINS: usize = 256;
const HIST_LEN: usize = TILES * TILES * BINS;
const MAX_PIXELS: usize = 4096 * 4096;

#[repr(C)]
#[derive(Clone, Copy, Debug)]
pub struct CdtTileCuts {
    pub x: [u32; TILES + 1],
    pub y: [u32; TILES + 1],
}

fn valid_cuts(cuts: &[u32; TILES + 1], extent: u32) -> bool {
    cuts[0] == 0 && cuts[TILES] == extent &&
        cuts.windows(2).all(|pair| pair[0] <= pair[1])
}

fn overlap(a: usize, a_len: usize, b: usize, b_len: usize) -> Option<bool> {
    let a_end = a.checked_add(a_len)?;
    let b_end = b.checked_add(b_len)?;
    Some(a < b_end && b < a_end)
}

fn accumulate(rgba: &[u8], width: usize, cuts: CdtTileCuts, hist: &mut [u32]) {
    hist.fill(0);
    let row_bytes = width * 4;
    // Keep the histogram of one tile hot in cache and walk contiguous
    // pixel runs. The old loop recomputes the float tile coordinate for
    // every pixel; the boundaries have already been fixed by C++.
    for (ty, row_bins) in hist.chunks_exact_mut(TILES * BINS).enumerate() {
        let y_begin = cuts.y[ty] as usize;
        let y_end = cuts.y[ty + 1] as usize;
        for (tx, bins) in row_bins.chunks_exact_mut(BINS).enumerate() {
            let begin = cuts.x[tx] as usize * 4;
            let end = cuts.x[tx + 1] as usize * 4;
            for y in y_begin..y_end {
                let offset = y * row_bytes;
                for pix in rgba[offset + begin..offset + end].chunks_exact(4) {
                    bins[usize::from(pix[2])] += 1;
                }
            }
        }
    }
}

/// Caller owns both direct-buffer ranges and the tile partition. Return
/// -1 before mutating output on malformed input; 0 for exactly 4096 counts.
///
/// # Safety
/// All live pointers must point to the described readable/writable lengths.
/// The histogram must be aligned and disjoint from both rgba and cuts;
/// cuts must be aligned. Borrowed data cannot be concurrently modified.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn yumi_core_cdt_histogram_v1(
    rgba: *const u8,
    rgba_len: usize,
    width: u32,
    height: u32,
    cuts: *const CdtTileCuts,
    hist: *mut u32,
    hist_len: usize,
) -> i32 {
    let Some(pixels) = (width as usize).checked_mul(height as usize) else { return -1; };
    if width < 4 || height < 4 || pixels > MAX_PIXELS ||
        pixels.checked_mul(4) != Some(rgba_len) || hist_len != HIST_LEN ||
        rgba.is_null() || cuts.is_null() || hist.is_null() ||
        !cuts.is_aligned() || !hist.is_aligned() {
        return -1;
    }
    if overlap(rgba.addr(), rgba_len, hist.addr(), HIST_LEN * 4) != Some(false) ||
        overlap(cuts.addr(), std::mem::size_of::<CdtTileCuts>(), hist.addr(), HIST_LEN * 4) != Some(false) {
        return -1;
    }
    let cuts = unsafe { cuts.read() };
    if !valid_cuts(&cuts.x, width) || !valid_cuts(&cuts.y, height) {
        return -1;
    }
    let rgba = unsafe { std::slice::from_raw_parts(rgba, rgba_len) };
    let hist = unsafe { std::slice::from_raw_parts_mut(hist, HIST_LEN) };
    accumulate(rgba, width as usize, cuts, hist);
    0
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn dimensions_channels_tiles() {
        let width = 7usize;
        let height = 5usize;
        let cuts = CdtTileCuts {x:[0,2,4,6,7],y:[0,1,2,4,5]};
        let mut rgba = vec![255u8;width*height*4];
        for (i,pixel) in rgba.chunks_exact_mut(4).enumerate() {
            pixel[2] = i as u8;
        }
        let mut hist = [1234u32;HIST_LEN];
        assert_eq!(unsafe {yumi_core_cdt_histogram_v1(rgba.as_ptr(),rgba.len(),width as u32,
            height as u32,&cuts,hist.as_mut_ptr(),hist.len())},0);
        assert_eq!(hist.iter().sum::<u32>(),35);
        for y in 0..height {
            for x in 0..width {
                let tx=cuts.x.windows(2).position(|w| x as u32>=w[0] && (x as u32)<w[1]).unwrap();
                let ty=cuts.y.windows(2).position(|w| y as u32>=w[0] && (y as u32)<w[1]).unwrap();
                assert_eq!(hist[(ty*4+tx)*256+y*width+x],1);
            }
        }
    }
    #[test]
    fn invalid_lengths_cuts_no_mutation() {
        let bytes=[2u8;64];
        let mut hist=[33u32;HIST_LEN];
        let cuts=CdtTileCuts{x:[0,1,2,3,4],y:[0,1,2,3,4]};
        let reversed=CdtTileCuts{x:[0,2,1,3,4],y:cuts.y};
        for (n,w,h,c,h_len) in [(63,4,4,&cuts,HIST_LEN),(64,3,4,&cuts,HIST_LEN),
                                   (64,4,4,&reversed,HIST_LEN),(64,4,4,&cuts,HIST_LEN-1),
                                   (64,u32::MAX,u32::MAX,&cuts,HIST_LEN)] {
            assert_eq!(unsafe{yumi_core_cdt_histogram_v1(bytes.as_ptr(),n,w,h,c,hist.as_mut_ptr(),h_len)},-1);
            assert!(hist.iter().all(|h|*h==33));
        }
        assert_eq!(unsafe{yumi_core_cdt_histogram_v1(hist.as_ptr().cast(),64,4,4,&cuts,hist.as_mut_ptr(),HIST_LEN)},-1);
        assert!(hist.iter().all(|h|*h==33));
    }
}
