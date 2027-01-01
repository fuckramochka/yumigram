//! Isolated F07 candidate: Java UTF-16 range semantics for one observed
//! MessageObject entity-normalization loop. Not wired into the application.

#[derive(Clone, Copy, Debug, Eq, PartialEq)]
pub struct EntityRange {
    pub offset: i32,
    pub length: i32,
}

#[derive(Clone, Copy, Debug, Eq, PartialEq)]
pub enum RangeResult {
    Skip,
    Keep { start_utf16: usize, end_utf16: usize },
    /// Java's `offset + length` wrapped as a signed `int`, so its `> text.length()`
    /// clamp did not run. Preserve that end value instead of silently repairing it.
    KeepWithWrappedEnd { start_utf16: usize, end_utf16: i32 },
}

/// Mirrors the range guard in MessageObject.java around lines 8505–8509.
/// Java String.length() is UTF-16 code units; callers must pass that length.
/// The caller's entity kind, ordering and overlap policy are deliberately untouched.
pub fn normalize_java_entity_range(entity: EntityRange, text_utf16_len: usize) -> RangeResult {
    if entity.length <= 0 || entity.offset < 0 || entity.offset as usize >= text_utf16_len {
        return RangeResult::Skip;
    }

    let start = entity.offset as usize;
    // The source guard evaluates `entity.offset + entity.length` as Java int.
    // Preserve its wrap behavior: an overflowed negative result bypasses the
    // clamp and leaves the original (invalid) range for downstream code.
    let java_end = entity.offset.wrapping_add(entity.length);
    if java_end < 0 {
        return RangeResult::KeepWithWrappedEnd { start_utf16: start, end_utf16: java_end };
    }
    let end = (java_end as usize).min(text_utf16_len);
    RangeResult::Keep { start_utf16: start, end_utf16: end }
}

/// Number of Java String indices in a Rust string. Useful at an adapter boundary;
/// the returned offsets can point between surrogate halves, just like Java indices.
pub fn java_utf16_len(text: &str) -> usize {
    text.encode_utf16().count()
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn matches_observed_skip_and_clamp_rules() {
        assert_eq!(normalize_java_entity_range(EntityRange { offset: 0, length: 1 }, 4), RangeResult::Keep { start_utf16: 0, end_utf16: 1 });
        assert_eq!(normalize_java_entity_range(EntityRange { offset: -1, length: 2 }, 4), RangeResult::Skip);
        assert_eq!(normalize_java_entity_range(EntityRange { offset: 1, length: 0 }, 4), RangeResult::Skip);
        assert_eq!(normalize_java_entity_range(EntityRange { offset: 4, length: 1 }, 4), RangeResult::Skip);
        assert_eq!(normalize_java_entity_range(EntityRange { offset: 2, length: 9 }, 4), RangeResult::Keep { start_utf16: 2, end_utf16: 4 });
    }

    #[test]
    fn supplementary_scalar_uses_two_java_indices() {
        assert_eq!(java_utf16_len("A😀B"), 4);
        assert_eq!(normalize_java_entity_range(EntityRange { offset: 1, length: 2 }, java_utf16_len("A😀B")), RangeResult::Keep { start_utf16: 1, end_utf16: 3 });
        // Java's range guard is code-unit based and does not require scalar boundaries.
        assert_eq!(normalize_java_entity_range(EntityRange { offset: 2, length: 1 }, java_utf16_len("A😀B")), RangeResult::Keep { start_utf16: 2, end_utf16: 3 });
    }

    #[test]
    fn combining_marks_are_separate_utf16_units() {
        assert_eq!(java_utf16_len("e\u{301}x"), 3);
        assert_eq!(normalize_java_entity_range(EntityRange { offset: 1, length: 1 }, 3), RangeResult::Keep { start_utf16: 1, end_utf16: 2 });
    }

    #[test]
    fn preserves_java_signed_int_overflow_before_clamp() {
        assert_eq!(
            normalize_java_entity_range(EntityRange { offset: 1, length: i32::MAX }, 4),
            RangeResult::KeepWithWrappedEnd { start_utf16: 1, end_utf16: i32::MIN }
        );
    }
}
