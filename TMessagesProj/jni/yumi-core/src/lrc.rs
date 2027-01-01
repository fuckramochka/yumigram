//! Pure synced-lyrics parser port of `org.telegram.ui.music.LrcParser`.
//! Indices are UTF-16 code units, matching Android `String` APIs.
//! LRC2 wire encoding retains row identity without duplicating timed word text.

#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Word { pub ms: i64, unclamped_ms: i64, pub text: String, pub start_index: usize, pub end_index: usize }
#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Line { pub ms: i64, pub text: String, pub words: Option<Vec<Word>>, repeat_offset_ms: i64 }
impl Line { pub fn word_time_ms(&self, i: usize) -> i64 { self.words.as_ref().and_then(|w| w.get(i)).map(|w| (w.unclamped_ms + self.repeat_offset_ms).max(0)).unwrap_or(0) } }

/// Return the last line whose clamped cue time is at or before `ms`, matching
/// `LrcParser.active`; lines are expected to be in the stable sorted order
/// returned by `parse`.
pub fn active_line_index(lines: &[Line], ms: i64) -> isize {
    let (mut low, mut high) = (0usize, lines.len());
    while low < high {
        let mid = low + (high - low) / 2;
        if lines[mid].ms <= ms { low = mid + 1; } else { high = mid; }
    }
    low as isize - 1
}

/// Return the UTF-16 end index of the last active word, or -1 when no word is
/// active, matching `LrcParser.activeWordEndIndex`.
pub fn active_word_end_index(line: Option<&Line>, ms: i64) -> isize {
    let Some(line) = line else { return -1; };
    let Some(words) = line.words.as_ref().filter(|words| !words.is_empty()) else { return -1; };
    // Java initializes this to zero when timed words exist, so a query before
    // the first word returns 0; only a line with no words returns -1.
    let mut end = 0usize;
    for (index, word) in words.iter().enumerate() {
        if line.word_time_ms(index) <= ms {
            end = word.end_index;
        } else {
            break;
        }
    }
    end as isize
}

const MAX_CUES: usize = 5000;
const MAX_WIRE_INPUT: usize = 256 * 1024;
const MAX_WIRE_OUTPUT: usize = 4 * 1024 * 1024;
const WIRE_MAGIC: u32 = 0x3243524c; // LRC2, little endian

fn jtrim(s: &str) -> &str {
    s.trim_matches(|c: char| (c as u32) <= 0x20)
}

fn digits(b: &[u8], mut i: usize, min: usize, max: usize) -> Option<(usize, u64)> {
    let start = i;
    let mut n = 0u64;
    while i < b.len() && b[i].is_ascii_digit() && i - start < max {
        n = n * 10 + (b[i] - b'0') as u64;
        i += 1;
    }
    (i - start >= min).then_some((i, n))
}

fn stamp(b: &[u8], i: usize, close: u8) -> Option<(usize, i64)> {
    if *b.get(i)? != if close == b']' { b'[' } else { b'<' } {
        return None;
    }
    let (j, m) = digits(b, i + 1, 1, 4)?;
    if *b.get(j)? != b':' {
        return None;
    }
    let (mut k, sec) = digits(b, j + 1, 2, 2)?;
    if sec > 59 {
        return None;
    }
    let mut frac = 0u64;
    if b.get(k).is_some_and(|x| *x == b'.' || *x == b':') {
        let start = k + 1;
        let (z, v) = digits(b, start, 1, 3)?;
        k = z;
        frac = v * 10u64.pow((3 - (k - start)) as u32);
    }
    if *b.get(k)? != close {
        return None;
    }
    Some((k + 1, m as i64 * 60_000 + sec as i64 * 1000 + frac as i64))
}

fn all_stamps(s: &str, close: u8) -> Vec<(usize, usize, i64)> {
    let b = s.as_bytes();
    let mut out = Vec::new();
    let mut i = 0;
    while i < b.len() {
        if let Some((e, t)) = stamp(b, i, close) {
            out.push((i, e, t));
            i = e;
        } else {
            i += 1;
        }
    }
    out
}

fn utf16_len(s: &str) -> usize {
    s.encode_utf16().count()
}

fn offset(input: &str) -> i64 {
    let b = input.as_bytes();
    let mut i = 0;
    while i + 8 < b.len() {
        if b[i..i + 8].eq_ignore_ascii_case(b"[offset:") {
            let mut k = i + 8;
            let mut sign = 1i64;
            if k < b.len() && (b[k] == b'+' || b[k] == b'-') {
                if b[k] == b'-' {
                    sign = -1;
                }
                k += 1;
            }
            if let Some((z, n)) = digits(b, k, 1, 8) {
                if b.get(z) == Some(&b']') {
                    return sign * n as i64;
                }
            }
        }
        i += 1;
    }
    0
}

#[derive(Debug)]
struct RowWord {
    unclamped_ms: i64,
    start_index: usize,
    end_index: usize,
    // Byte ranges exist only to reconstruct the isolated value-based Rust
    // API. LRC2 uses the UTF-16 ranges, not another copy of the text.
    byte_start: usize,
    byte_end: usize,
}

#[derive(Debug)]
struct Row {
    text: String,
    words: Option<Vec<RowWord>>,
    // Preserve one row per repeated cue list. Its text/words are shared by Java.
    cues: Vec<(i64, i64)>,
}

fn append_segment(
    output: &mut String,
    units: &mut usize,
    words: &mut Vec<RowWord>,
    segment: &str,
    pending: Option<i64>,
    shift: i64,
) {
    let start = *units;
    let byte_start = output.len();
    *units += utf16_len(segment);
    output.push_str(segment);
    if let Some(time) = pending.filter(|_| !jtrim(segment).is_empty()) {
        words.push(RowWord {
            unclamped_ms: time - shift,
            start_index: start,
            end_index: *units,
            byte_start,
            byte_end: output.len(),
        });
    }
}

fn parse_rows(input: &str) -> Option<Vec<Row>> {
    let shift = offset(input);
    let mut out = Vec::new();
    let mut cue_count = 0usize;
    for row in input.split(['\r', '\n']) {
        let cues = all_stamps(row, b']');
        if cues.is_empty() {
            continue;
        }
        let mut raw = String::new();
        let mut pos = 0;
        for (a, b, _) in &cues {
            raw.push_str(&row[pos..*a]);
            pos = *b;
        }
        raw.push_str(&row[pos..]);
        let raw = jtrim(&raw);
        if raw.is_empty() {
            continue;
        }
        let tags = all_stamps(raw, b'>');
        let (text, words) = if tags.is_empty() {
            (raw.to_owned(), None)
        } else {
            // Tags are non-overlapping. Reserve only the cleaned text length
            // and retain this same buffer after trimming instead of copying it.
            let tag_bytes: usize = tags.iter().map(|(a, b, _)| b - a).sum();
            let mut sb = String::with_capacity(raw.len() - tag_bytes);
            let mut units = 0usize;
            let mut last = 0;
            let mut pending = None;
            let mut words = Vec::new();
            for (a, b, t) in tags {
                if a > last {
                    append_segment(
                        &mut sb, &mut units, &mut words, &raw[last..a], pending, shift,
                    );
                }
                pending = Some(t);
                last = b;
            }
            if last < raw.len() {
                append_segment(
                    &mut sb, &mut units, &mut words, &raw[last..], pending, shift,
                );
            }

            let trimmed = jtrim(&sb);
            if trimmed.is_empty() {
                continue;
            }
            let trimmed_len = trimmed.len();
            let leading_bytes = sb.len() - sb.trim_start_matches(|c: char| c as u32 <= 0x20).len();
            // All Java-trimmed characters are ASCII (<= 0x20), so byte
            // counts equal UTF-16 unit counts here; no second full row scan.
            let leading = leading_bytes;
            let trimmed_units = units - (sb.len() - trimmed_len);
            if leading > 0 || trimmed_units != units {
                let trimmed_end_bytes = leading_bytes + trimmed_len;
                words.retain_mut(|w| {
                    // Trim boundaries are scalar aligned; clip in both units
                    // without allocating a segment or rescanning the row.
                    let start = w.start_index.max(leading);
                    let end = w.end_index.min(leading + trimmed_units);
                    if end <= start {
                        return false;
                    }
                    w.start_index = start - leading;
                    w.end_index = end - leading;
                    w.byte_start = w.byte_start.max(leading_bytes) - leading_bytes;
                    w.byte_end = w.byte_end.min(trimmed_end_bytes) - leading_bytes;
                    true
                });
            }
            sb.truncate(leading_bytes + trimmed_len);
            if leading_bytes > 0 {
                drop(sb.drain(..leading_bytes));
            }
            (sb, (!words.is_empty()).then_some(words))
        };

        cue_count = cue_count.checked_add(cues.len())?;
        if cue_count > MAX_CUES {
            // Java discards every line when adding the 5001st valid cue.
            return None;
        }
        let first = cues[0].2;
        out.push(Row {
            text,
            words,
            cues: cues.into_iter().map(|(_, _, t)| ((t - shift).max(0), t - first)).collect(),
        });
    }
    Some(out)
}

pub fn parse(input: Option<&str>) -> Vec<Line> {
    let Some(rows) = input.and_then(parse_rows) else {
        return Vec::new();
    };
    let mut out = Vec::new();
    for row in rows {
        let words = row.words.map(|words| words.into_iter().map(|w| Word {
            ms: w.unclamped_ms.max(0),
            unclamped_ms: w.unclamped_ms,
            text: row.text[w.byte_start..w.byte_end].to_owned(),
            start_index: w.start_index,
            end_index: w.end_index,
        }).collect::<Vec<_>>());
        for (ms, repeat_offset_ms) in row.cues {
            out.push(Line {
                ms,
                text: row.text.clone(),
                words: words.clone(),
                repeat_offset_ms,
            });
        }
    }
    out.sort_by_key(|l| l.ms);
    out
}

struct Wire {
    bytes: Vec<u8>,
    max: usize,
}

impl Wire {
    fn push(&mut self, x: &[u8]) -> Option<()> {
        if self.bytes.len().checked_add(x.len())? > self.max {
            return None;
        }
        self.bytes.extend_from_slice(x);
        Some(())
    }

    fn u32(&mut self, n: u32) -> Option<()> { self.push(&n.to_le_bytes()) }
    fn i64(&mut self, n: i64) -> Option<()> { self.push(&n.to_le_bytes()) }
    fn count(&mut self, n: usize) -> Option<()> { self.u32(u32::try_from(n).ok()?) }
    fn text(&mut self, s: &str) -> Option<()> {
        self.count(s.len())?;
        self.push(s.as_bytes())
    }
}

/// Serialize one bounded immutable parse batch to the compact LRC2 wire protocol.
/// Input must be valid UTF-8; Java retains legacy for unpaired UTF-16 surrogates.
/// Line groups preserve Java's shared word-list identity on repeated cues.
/// Integers are little endian; each row text has an unsigned UTF-8 byte length.
/// Word records carry only time and scalar-aligned UTF-16 range (16 bytes).
/// Java reconstructs Word.text from the already decoded row string.
/// The caller receives no partial output on input/output rejection.
pub fn parse_wire(input: &[u8], max_output: usize) -> Option<Vec<u8>> {
    if input.len() > MAX_WIRE_INPUT {
        return None;
    }
    let input = std::str::from_utf8(input).ok()?;
    let rows = parse_rows(input).unwrap_or_default();
    let mut wire = Wire { bytes: Vec::new(), max: max_output.min(MAX_WIRE_OUTPUT) };
    wire.u32(WIRE_MAGIC)?;
    wire.count(rows.len())?;
    for row in rows {
        wire.text(&row.text)?;
        if let Some(words) = row.words {
            wire.count(words.len())?;
            for word in words {
                wire.i64(word.unclamped_ms)?;
                wire.count(word.start_index)?;
                wire.count(word.end_index)?;
            }
        } else {
            wire.u32(u32::MAX)?; // Java null list
        }
        wire.count(row.cues.len())?;
        for (ms, repeat) in row.cues {
            wire.i64(ms)?;
            wire.i64(repeat)?;
        }
    }
    Some(wire.bytes)
}

/// Return the last line whose clamped timestamp is at or before `ms`, or -1
/// when playback is before the first line. Mirrors `LrcParser.active`'s
/// upper-bound binary search over the stable timestamp-sorted result.
pub fn active(lines: &[Line], ms: i64) -> isize {
    let mut low = 0usize;
    let mut high = lines.len();
    while low < high {
        let mid = low + (high - low) / 2;
        if lines[mid].ms <= ms {
            low = mid + 1;
        } else {
            high = mid;
        }
    }
    low as isize - 1
}

#[cfg(test)] mod tests {
 use super::*;
 #[test] fn java_parser_corpus_cases(){
  let v=parse(Some("[01:04.123][00:03.4]repeat\r\n[00:25.07]middle")); assert_eq!(v.iter().map(|x|x.ms).collect::<Vec<_>>(),vec![3400,25070,64123]);
  assert!(parse(Some("[ar:Artist]\n[99:99]x\nplain text\n[01:00]")).is_empty());
  assert_eq!(parse(Some("[offset:+200]\n[00:00.1]a"))[0].ms,0);
  let v=parse(Some("[00:10][01:10]<00:10>Hear <00:10.8>me"));assert_eq!(v[1].word_time_ms(0),70000);assert_eq!(v[1].word_time_ms(1),70800);
  assert_eq!(parse(Some("[00:12]first\n[00:12]second")).iter().map(|l|l.text.as_str()).collect::<Vec<_>>(),vec!["first","second"]);
 }
 #[test] fn wire_bounds_and_atomic_rejection() {
     assert_eq!(parse_wire(b"", 8).unwrap(), b"LRC2\0\0\0\0");
     assert!(parse_wire(b"", 7).is_none());
     assert!(parse_wire(&[0xff], MAX_WIRE_OUTPUT).is_none());
     assert!(parse_wire(&vec![0; MAX_WIRE_INPUT + 1], MAX_WIRE_OUTPUT).is_none());
     let text = "[00:00][01:00]<00:00>🌙 <00:01>é";
     let complete = parse_wire(text.as_bytes(), MAX_WIRE_OUTPUT).unwrap();
     assert_eq!(parse_wire(text.as_bytes(), complete.len()).unwrap(), complete);
     assert!(parse_wire(text.as_bytes(), complete.len() - 1).is_none());
     assert_eq!(u32::from_le_bytes(complete[4..8].try_into().unwrap()), 1);
     // Repeat groups are not duplicated even with a near-maximum cue count.
     let repeated = format!("{}<00:00>{}", "[00:00]".repeat(MAX_CUES), "X".repeat(100_000));
     let wire = parse_wire(repeated.as_bytes(), MAX_WIRE_OUTPUT).unwrap();
     assert!(wire.len() < 300_000);
     let overflow = format!("{}x", "[00:00]".repeat(MAX_CUES + 1));
     assert_eq!(parse_wire(overflow.as_bytes(), MAX_WIRE_OUTPUT).unwrap(), b"LRC2\0\0\0\0");
 }
 #[test] fn compact_wire_uses_ranges_and_value_api_preserves_trimmed_words() {
     let source = "[00:01][00:02]<00:01>  😀x <00:01.5>é <00:02>\u{1f}  ";
     let lines = parse(Some(source));
     assert_eq!(lines.len(), 2);
     assert_eq!(lines[0].text, "😀x é");
     let words = lines[0].words.as_ref().unwrap();
     assert_eq!(words.len(), 2);
     assert_eq!((&*words[0].text, words[0].start_index, words[0].end_index), ("😀x ", 0, 4));
     assert_eq!((&*words[1].text, words[1].start_index, words[1].end_index), ("é", 4, 5));
     let wire = parse_wire(source.as_bytes(), MAX_WIRE_OUTPUT).unwrap();
     // One row text, two 16-byte range records and two 16-byte cue records.
     assert_eq!(wire.len(), 8 + 4 + "😀x é".len() + 4 + 2 * 16 + 4 + 2 * 16);
     assert_eq!(&wire[..4], b"LRC2");
 }
 #[test] fn utf16_indices_and_fraction_padding(){let v=parse(Some("[00:01.2]<00:01.2>😀x <00:02.34>é"));let w=v[0].words.as_ref().unwrap();assert_eq!(w[0].ms,1200);assert_eq!((w[0].start_index,w[0].end_index),(0,4));assert_eq!(w[1].ms,2340);assert_eq!((w[1].start_index,w[1].end_index),(4,5));}
}
