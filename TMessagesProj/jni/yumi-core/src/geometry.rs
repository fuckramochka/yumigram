//! Candidate pure geometry shared by profile gift orbit fixtures.
//! Physical simulation, Android gestures, rendering and data ownership stay in their current owners.

#[derive(Clone, Copy, Debug, PartialEq)]
pub struct Ring {
    pub radius: f64,
    pub tilt: f64,
    pub roll: f64,
    pub size: f64,
}

pub const RINGS: [Ring; 3] = [
    Ring { radius: 96.0, tilt: 30.0_f64.to_radians(), roll: 14.0_f64.to_radians(), size: 30.0 },
    Ring { radius: 138.0, tilt: 26.0_f64.to_radians(), roll: -10.0_f64.to_radians(), size: 26.0 },
    Ring { radius: 176.0, tilt: 22.0_f64.to_radians(), roll: 6.0_f64.to_radians(), size: 22.0 },
];

pub fn ring_index(gift: usize) -> usize {
    match gift % 3 { 0 => 1, 1 => 0, _ => 2 }
}

/// Match `ProfileGiftOrbit.crowdScale`: full size through three gifts, then
/// shrink by 0.06 per additional gift with a 0.5 lower bound.
pub fn crowd_scale(count: usize) -> f64 {
    if count <= 3 {
        1.0
    } else {
        (0.92 - 0.06 * (count - 4) as f64).max(0.5)
    }
}

/// Base phase for a gift's source position. Mirrors `ProfileGiftsView`'s
/// float arithmetic and position grouping (`slot + ring row`). The Java
/// source receives a non-negative `int` position; callers must pass that
/// effective position (including the view's fallback index when unset).
pub fn base_angle(position: usize) -> f64 {
    let slot = (position % 3) as f32;
    let row = (position / 3) as f32;
    f64::from(0.6_f32 + slot * (std::f64::consts::TAU / 3.0) as f32
        + row * std::f64::consts::PI as f32)
}

/// Project a ring point using the source convention: screen y points down; z is toward viewer.
/// This candidate follows the exact Java source `ringPoint` equations and is not yet wired to JNI.
pub fn ring_point(ring: Ring, angle: f64, scale: f64, center_x: f64, center_y: f64) -> (f64, f64, f64) {
    let (sin_a, cos_a) = angle.sin_cos();
    let (sin_roll, cos_roll) = ring.roll.sin_cos();
    let (sin_tilt, cos_tilt) = ring.tilt.sin_cos();
    let r = ring.radius * scale;
    let u = r * cos_a;
    let v = r * sin_a * sin_tilt;
    let z = r * sin_a * cos_tilt;
    (center_x + u * cos_roll - v * sin_roll,
     center_y + u * sin_roll + v * cos_roll,
     z)
}

/// Return the Java `ProfileGiftOrbit.ringsExtent` half-width and half-height.
/// The Java method samples 36 points per ring, expands each by `size * scale * 1.4`,
/// then narrows each final extent to `float`.
pub fn rings_extent(rings: &[Ring], scale: f64, center_x: f64, center_y: f64) -> (f32, f32) {
    let mut width: f64 = 0.0;
    let mut height: f64 = 0.0;
    for ring in rings {
        let margin = ring.size * scale * 1.4;
        for step in 0..36 {
            let angle = std::f64::consts::TAU * step as f64 / 36.0;
            let (x, y, _) = ring_point(*ring, angle, scale, center_x, center_y);
            let candidate_width = (x - center_x).abs() + margin;
            let candidate_height = (y - center_y).abs() + margin;
            // Java Math.max propagates NaN; f64::max instead returns the non-NaN operand.
            width = if width.is_nan() || candidate_width.is_nan() { f64::NAN } else { width.max(candidate_width) };
            height = if height.is_nan() || candidate_height.is_nan() { f64::NAN } else { height.max(candidate_height) };
        }
    }
    (width as f32, height as f32)
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test] fn ring_assignment_matches_source() {
        assert_eq!((0..6).map(ring_index).collect::<Vec<_>>(), vec![1,0,2,1,0,2]);
    }
    #[test] fn cardinal_points_are_finite_and_centered() {
        for ring in RINGS { for a in [0.0, std::f64::consts::FRAC_PI_2, std::f64::consts::PI, -std::f64::consts::FRAC_PI_2] {
            let p = ring_point(ring, a, 1.0, 100.0, 200.0);
            assert!(p.0.is_finite() && p.1.is_finite() && p.2.is_finite());
            if a == 0.0 { assert!((p.2).abs() < 1e-12); }
        }}
    }
}
