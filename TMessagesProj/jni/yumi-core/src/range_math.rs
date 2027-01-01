//! Pure range arithmetic extracted from FileStreamLoadOperation.read().
//! This does not model FileLoader availability, file publication, wakeups, or IO.

/// Clamp a requested read count to the stream's remaining byte budget.
///
/// Java uses `(int) Math.min(readLength, bytesRemaining)` where both values are
/// non-negative in the read loop. The Rust API uses u64 for remaining and usize
/// for the caller buffer request, then safely caps to the representable usize.
pub fn read_limit(read_length: usize, bytes_remaining: u64) -> usize {
    read_length.min(bytes_remaining.min(usize::MAX as u64) as usize)
}

/// Remaining bytes after opening a valid document range, optionally limited by
/// the DataSpec request length. `None` corresponds to C.LENGTH_UNSET.
pub fn initial_remaining(document_size: u64, position: u64, requested_length: Option<u64>) -> Option<u64> {
    if position > document_size {
        return None;
    }
    let available = document_size - position;
    Some(requested_length.map_or(available, |requested| available.min(requested)))
}

/// Remaining bytes after switching to a finalized file, retaining the original
/// requested-length cap after already transferred bytes.
pub fn finalized_remaining(
    file_length: u64,
    current_offset: u64,
    requested_length: Option<u64>,
    bytes_transferred: u64,
) -> u64 {
    let file_available = file_length.saturating_sub(current_offset);
    requested_length.map_or(file_available, |requested| {
        file_available.min(requested.saturating_sub(bytes_transferred))
    })
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn initial_range_matches_document_and_requested_caps() {
        assert_eq!(initial_remaining(100, 20, None), Some(80));
        assert_eq!(initial_remaining(100, 20, Some(12)), Some(12));
        assert_eq!(initial_remaining(100, 20, Some(200)), Some(80));
    }

    #[test]
    fn invalid_position_is_rejected_and_end_position_is_empty() {
        assert_eq!(initial_remaining(10, 10, None), Some(0));
        assert_eq!(initial_remaining(10, 11, None), None);
    }

    #[test]
    fn read_limit_never_exceeds_remaining_or_request() {
        assert_eq!(read_limit(64, 10), 10);
        assert_eq!(read_limit(8, 10), 8);
        assert_eq!(read_limit(8, 0), 0);
    }

    #[test]
    fn finalized_file_is_capped_by_file_and_original_request() {
        assert_eq!(finalized_remaining(100, 20, Some(50), 15), 35);
        assert_eq!(finalized_remaining(100, 20, Some(200), 15), 80);
        assert_eq!(finalized_remaining(100, 120, None, 0), 0);
        assert_eq!(finalized_remaining(100, 20, Some(10), 15), 0);
    }
}
