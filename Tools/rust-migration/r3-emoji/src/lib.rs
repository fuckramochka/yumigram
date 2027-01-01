//! Isolated source-equivalent UTF-16 range parser candidate for the Java
//! Emoji.parseEmojis(String, int[]) entry. This crate is not linked into the app.
//! Input is code units, including isolated surrogates; output "code" is not
//! necessarily a substring (variation selectors can be omitted by Java).
//! Android spans, drawables, preferences, plugin callbacks, account and data
//! ownership remain untouched.

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct Range {
    pub start: usize,
    pub end: usize,
    pub code: Vec<u16>,
}
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct Parsed {
    pub ranges: Vec<Range>,
    pub emoji_only: Option<i32>,
}

#[inline]
fn keycap(c: u16) -> bool { (48..=57).contains(&c) || c == 35 || c == 42 }
#[inline]
fn selector(c: u16) -> bool { (0xfe00..=0xfe0f).contains(&c) }
#[inline]
fn modifier(c: u16) -> bool { (0xdffb..=0xdfff).contains(&c) }
#[inline]
fn ordinary(c: u16) -> bool { c != 0xfe0f && c != 10 && c != 32 && c != 9 }

/// A conservative preflight. If no code unit could start an emoji or trigger
/// the Java variation-selector/keycap lookahead, every unit is processed in
/// the plain-text branch. This includes ordinary non-Latin text.
#[inline]
fn possible_emoji_or_selector(c: u16) -> bool {
    matches!(c,0x00a9|0x00ae) || (0x203c..=0x3299).contains(&c)
        || (0xd83c..=0xd83e).contains(&c) || selector(c)
}

/// The table must come from the current Java EmojiData.dataCharsMap oracle.
/// No assumptions are made about Unicode-version membership or defaults.
pub fn parse(cs: &[u16], initial_only: Option<i32>, table: &[bool; 65536]) -> Parsed {
    let mut ranges = Vec::new();
    let mut only = initial_only;
    let mut only_active = only.is_some();
    if cs.is_empty() { return Parsed { ranges, emoji_only: only }; }
    // Plain text cannot enter an emoji branch or consume a variation
    // selector; preserve Java's unusual caller-supplied counter.
    if cs.iter().all(|&c| !possible_emoji_or_selector(c)) {
        if only_active && cs.iter().any(|&c| ordinary(c)) { only = Some(0); }
        return Parsed { ranges, emoji_only: only };
    }
    let n = cs.len();
    let mut buf: i64 = 0;
    let mut start = None;
    let mut span_len = 0usize;
    let mut previous = 0usize;
    let mut code = Vec::with_capacity(16);
    let mut done = false;
    let mut reset = false;
    let mut i = 0usize;
    while i < n {
        let mut c = cs[i];
        let mut not_only = false;
        if (0xd83c..=0xd83e).contains(&c) ||
            (buf != 0 && ((buf as u64) & 0xffffffff00000000) == 0 &&
             (buf & 0xffff) == 0xd83c && (0xdde6..=0xddff).contains(&c)) {
            if start.is_none() { start = Some(i); }
            else if reset { start = Some(i); span_len = 0; reset = false; }
            code.push(c); span_len += 1;
            buf = (buf << 16) | i64::from(c);
        } else if (!code.is_empty() && matches!(c, 0x2640 | 0x2642 | 0x2695))
            || (buf > 0 && (c & 0xf000) == 0xd000) {
            code.push(c); span_len += 1; buf = 0; done = true;
        } else if c == 0x20e3 {
            if i > 0 && keycap(cs[previous]) {
                start = Some(previous); span_len = i - previous + 1;
                code.push(cs[previous]); code.push(c); done = true; reset = false;
            }
        } else if (matches!(c, 0x00a9 | 0x00ae) || (0x203c..=0x3299).contains(&c)) && table[c as usize] {
            if start.is_none() { start = Some(i); }
            else if reset { start = Some(i); span_len = 0; reset = false; }
            span_len += 1; code.push(c); done = true;
        } else if start.is_some() {
            code.clear(); start = None; span_len = 0; done = false; reset = false;
        } else if ordinary(c) {
            not_only = true;
        }
        if done && i + 2 < n {
            let next = cs[i + 1];
            if next == 0xd83c {
                if modifier(cs[i+2]) {
                    code.extend_from_slice(&cs[i+1..i+3]); span_len += 2; i += 2;
                }
            } else if code.starts_with(&[0xd83c, 0xdff4]) && next == 0xdb40 {
                i += 1;
                loop {
                    if i < n { code.push(cs[i]); }
                    if i+1 < n { code.push(cs[i+1]); }
                    span_len += 2; i += 2;
                    if i >= n || cs[i] != 0xdb40 { i -= 1; break; }
                }
            }
        }
        previous = i;
        let prev_ch = c;
        for a in 0..3 {
            if i + 1 >= n { continue; }
            c = cs[i+1];
            if a == 1 {
                if c == 0x200d && !code.is_empty() {
                    not_only = false; code.push(c);
                    i += 1; span_len += 1; done = false;
                }
            } else if keycap(prev_ch) {
                if selector(c) {
                    start = Some(previous); reset = true;
                    i += 1; span_len += 1;
                    if !done { done = i + 1 >= n; }
                }
            } else if start.is_some() && selector(c) {
                i += 1; span_len += 1;
                if !done { done = i + 1 >= n; }
            }
        }
        if not_only && only_active {
            only = Some(0); only_active = false;
        }
        if done && i + 2 < n && cs[i+1] == 0xd83c && modifier(cs[i+2]) {
            code.extend_from_slice(&cs[i+1..i+3]); span_len += 2; i += 2;
        }
        if done {
            if only_active { only = only.map(|value| value.wrapping_add(1)); }
            if let Some(s) = start {
                if s + span_len <= n { ranges.push(Range{start:s,end:s+span_len,code:code.clone()}); }
            }
            span_len = 0; start = None; code.clear(); done = false; reset = false;
        }
        i += 1;
    }
    if only_active && !code.is_empty() { only = Some(0); }
    Parsed { ranges, emoji_only: only }
}
