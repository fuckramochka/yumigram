//! Exact integer artwork blur kernel for the QA-gated native candidate.
//! The Java owner always scales artwork to 64x64 and passes radius six.
//! Keep other dimensions/radii on the Java path until separately qualified.

const SIDE: usize = 64;
pub const PIXELS: usize = SIDE * SIDE;
const RADIUS: usize = 6;
const DIV: u64 = (RADIUS * 2 + 1) as u64;

// Three independent 16-bit lanes: max sum 13 * 255 = 3315.
// Even add-before-sub stays under 16 bits, and the removed pixel is in the
// previous window, so no inter-lane carry or borrow can occur.
#[inline(always)]
fn lanes(p: u32) -> u64 {
    ((p as u64 & 0x00ff0000) << 16) | ((p as u64 & 0x0000ff00) << 8) | (p as u64 & 0xff)
}

#[inline(always)]
fn rgba(sum: u64) -> u32 {
    let r = (sum >> 32) / DIV;
    let g = ((sum >> 16) & 0xffff) / DIV;
    let b = (sum & 0xffff) / DIV;
    0xff000000 | (r as u32) << 16 | (g as u32) << 8 | b as u32
}

// A single contiguous-row pass plus transposed output. The second pass
// consumes the transposed array in contiguous order and restores orientation.
// This is mathematically the same as the Java horizontal then vertical pass:
// quantize after each pass, replicate edge pixels, force alpha to 255.
fn row_pass_transpose(input: &[u32; PIXELS], output: &mut [u32; PIXELS]) {
    for y in 0..SIDE {
        let row = &input[y * SIDE..(y + 1) * SIDE];
        let mut sum = (RADIUS + 1) as u64 * lanes(row[0]);
        for &p in &row[1..=RADIUS] {
            sum += lanes(p);
        }
        for x in 0..RADIUS {
            output[x * SIDE + y] = rgba(sum);
            sum += lanes(row[x + RADIUS + 1]);
            sum -= lanes(row[0]);
        }
        for x in RADIUS..SIDE - RADIUS - 1 {
            output[x * SIDE + y] = rgba(sum);
            sum += lanes(row[x + RADIUS + 1]);
            sum -= lanes(row[x - RADIUS]);
        }
        for x in SIDE - RADIUS - 1..SIDE {
            output[x * SIDE + y] = rgba(sum);
            sum += lanes(row[SIDE - 1]);
            sum -= lanes(row[x - RADIUS]);
        }
    }
}

pub fn blur(pixels: &mut [u32; PIXELS]) {
    let mut scratch = [0; PIXELS];
    for _ in 0..3 {
        row_pass_transpose(pixels, &mut scratch);
        row_pass_transpose(&scratch, pixels);
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn uniform_alpha() {
        let mut p = [0x127f6b4d; PIXELS];
        blur(&mut p);
        assert!(p.iter().all(|&v| v == 0xff7f6b4d));
    }
}
