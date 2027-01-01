//! Music-library projection kernels based on `MusicLibraryFilter`.
//! The original scalar-string prototype remains an isolated approximation.
//! The v1 batched UTF-16 path accepts normalization and ordering from Java,
//! avoiding Unicode table/version differences and preserving String.contains
//! semantics. Android selection remains explicitly QA-gated.

use std::cmp::Ordering;
use std::collections::HashMap;

pub const ALL: i32 = 0;
pub const DOWNLOADS: i32 = 3;
pub const ARTISTS: i32 = 4;
pub const ALBUMS: i32 = 5;

#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Track<T> {
    pub value: T,
    pub title: String,
    pub author: String,
    pub album: String,
    pub downloaded: bool,
}

#[derive(Clone, Debug, PartialEq, Eq)]
pub enum Row<T> {
    Song(Track<T>),
    Group { name: String, count: usize },
}

fn lower_root(s: &str) -> String {
    // Rust's Unicode lowercase expansion is locale independent, matching the
    // intended Locale.ROOT contract for normal text; see module-level caveat.
    s.chars().flat_map(char::to_lowercase).collect()
}

fn trim_java(s: &str) -> &str {
    // Java String.trim() removes UTF-16 code units <= U+0020, unlike Rust's
    // Unicode-aware str::trim(). These are BMP code points, so char boundaries
    // match the Java rule exactly for valid UTF-8 strings.
    s.trim_matches(|ch: char| (ch as u32) <= 0x20)
}

fn cmp_ignore_case(a: &str, b: &str) -> Ordering {
    // Java CASE_INSENSITIVE_ORDER compares case-insensitive UTF-16 chars.
    // Whole-string lowercase differs for dotted/dotless I (Java's per-char
    // upper-then-lower comparison equates them with I) and final sigma. Fold
    // those simple one-char equivalence classes before the existing Unicode
    // lowercase approximation; remaining Unicode behavior still needs oracle
    // coverage before production integration.
    fn key(s: &str) -> String {
        s.chars().flat_map(|ch| match ch {
            '\u{0130}' | '\u{0131}' => 'i'.to_lowercase(), // İ, ı -> i
            '\u{03C2}' => '\u{03C3}'.to_lowercase(),       // final sigma -> σ
            other => other.to_lowercase(),
        }).collect()
    }
    key(a).cmp(&key(b))
}

pub fn category_for(category: i32, list: Option<&str>) -> i32 {
    if list.is_some_and(|name| name.starts_with("list/")) { ALL } else { category }
}

pub fn selected_tab(category: i32, list: Option<&str>) -> Option<i32> {
    if list.is_some_and(|name| name.starts_with("list/")) { None } else { Some(category) }
}

pub fn snapshot<T: Clone>(input: impl IntoIterator<Item = Track<T>>, category: i32) -> Vec<Track<T>> {
    let mut rows: Vec<_> = input.into_iter().map(|mut t| {
        if category != ALBUMS { t.album.clear(); }
        t
    }).collect();
    if category == ARTISTS {
        rows.sort_by(|a, b| cmp_ignore_case(&a.author, &b.author));
    } else if category == ALBUMS {
        rows.sort_by(|a, b| cmp_ignore_case(&a.album, &b.album));
    }
    rows
}

pub fn project<T: Clone + Eq>(entries: &[Track<T>], category: i32, group: Option<&str>, raw_query: &str) -> Vec<Row<T>> {
    let query = lower_root(trim_java(raw_query));
    let mut songs = Vec::new();
    let mut groups: Vec<(String, usize)> = Vec::new();
    let mut group_indices: HashMap<&str, usize> = HashMap::new();
    for t in entries {
        if !query.is_empty() {
            let mut haystack = format!("{} {}", t.title, t.author);
            if category == ALBUMS { haystack.push(' '); haystack.push_str(&t.album); }
            if !lower_root(&haystack).contains(&query) { continue; }
        }
        if category == ARTISTS || category == ALBUMS {
            let key = if category == ARTISTS { &t.author } else { &t.album };
            match group {
                None => {
                    if let Some(&index) = group_indices.get(key.as_str()) {
                        groups[index].1 += 1;
                    } else {
                        let index = groups.len();
                        group_indices.insert(key.as_str(), index);
                        groups.push((key.clone(), 1));
                    }
                    continue;
                }
                Some(selected) if selected == key => {}
                Some(_) => continue,
            }
        }
        if category == DOWNLOADS && !t.downloaded { continue; }
        songs.push(Row::Song(t.clone()));
    }
    if group.is_none() && (category == ARTISTS || category == ALBUMS) {
        songs.extend(groups.into_iter().map(|(name, count)| Row::Group { name, count }));
    }
    songs
}

#[cfg(test)]
mod tests {
    use super::*;
    fn t(id: u8, title: &str, author: &str, album: &str, downloaded: bool) -> Track<u8> {
        Track { value: id, title: title.into(), author: author.into(), album: album.into(), downloaded }
    }

    #[test]
    fn categories_groups_search_downloads_and_playlist_reset() {
        let src = vec![t(1,"Snow","Björk","December",true), t(2,"Rain","Björk","December",false), t(3,"Ångström","Zed","",true)];
        let albums = snapshot(src.clone(), ALBUMS);
        assert_eq!(project(&albums, ALBUMS, None, " SNOW "), vec![Row::Group { name:"December".into(), count:1 }]);
        assert_eq!(project(&albums, ALBUMS, Some("December"), "rain"), vec![Row::Song(t(2,"Rain","Björk","December",false))]);
        assert_eq!(project(&snapshot(src.clone(), DOWNLOADS), DOWNLOADS, None, "" ).len(), 2);
        assert_eq!(project(&snapshot(src.clone(), ARTISTS), ARTISTS, None, "" ).len(), 2);
        assert_eq!(category_for(ALBUMS, Some("list/Mixes")), ALL);
        assert_eq!(selected_tab(ALBUMS, Some("list/Mixes")), None);
        assert_eq!(project(&snapshot(src, ALL), ALL, None, "ångström").len(), 1);
    }

    #[test]
    fn equal_sort_keys_keep_input_order_and_duplicate_values_remain_distinct() {
        let src = vec![t(9,"Z","A","Same",true), t(4,"A","A","Same",true), t(4,"A","A","Same",true)];
        let sorted = snapshot(src, ALBUMS);
        assert_eq!(sorted.iter().map(|x| x.value).collect::<Vec<_>>(), vec![9,4,4]);
        assert_eq!(project(&sorted, ALBUMS, Some("Same"), "").len(), 3);
    }
}

/// Exact projection over Java-owned, already-normalized UTF-16 snapshots.
///
/// Java preserves its own Locale.ROOT lowercasing, null-to-empty conversion,
/// stable category sorting and exact group equality. Group IDs are assigned by
/// Java and are in 0..row_count; -1 denotes no selected group. Non-group tabs
/// ignore group IDs. For output, each pair stores a row's original position and
/// zero (song), or the position of the group's first matching row and its count.
/// No Java object, account state or mutable callback crosses this boundary.
/// `None` rejects the invocation before writing any result.
pub fn project_utf16_v1(
    text: &[u16],
    offsets: &[i32],
    groups: &[i32],
    downloaded: &[u8],
    query: &[u16],
    category: i32,
    selected_group: i32,
    out: &mut [i32],
) -> Option<usize> {
    const MAX_ROWS: usize = 100_000;
    const MAX_TEXT: usize = 4 * 1024 * 1024;
    const MAX_QUERY: usize = 16 * 1024;
    let n = groups.len();
    if n > MAX_ROWS
        || text.len() > MAX_TEXT
        || query.len() > MAX_QUERY
        || offsets.len() != n + 1
        || downloaded.len() != n
        || out.len() < 2 * n
        || offsets.first() != Some(&0)
        || offsets.last().copied() != Some(text.len() as i32)
        || offsets.windows(2).any(|pair| pair[0] > pair[1])
        || groups.iter().any(|&group| group < 0 || group as usize >= n)
        || downloaded.iter().any(|&flag| flag > 1)
        || selected_group < -1
        || (selected_group >= 0 && selected_group as usize >= n)
    {
        return None;
    }

    // Linear substring search in Java code units, including isolated
    // surrogates; decoding to Unicode scalars would change String.contains.
    let mut prefix = vec![0usize; query.len()];
    for i in 1..query.len() {
        let mut j = prefix[i - 1];
        while j != 0 && query[j] != query[i] {
            j = prefix[j - 1];
        }
        if query[j] == query[i] {
            j += 1;
        }
        prefix[i] = j;
    }
    let contains = |s: &[u16]| {
        if query.is_empty() {
            return true;
        }
        let mut j = 0;
        for &unit in s {
            while j != 0 && query[j] != unit {
                j = prefix[j - 1];
            }
            if query[j] == unit {
                j += 1;
            }
            if j == query.len() {
                return true;
            }
        }
        false
    };

    let grouped = category == ARTISTS || category == ALBUMS;
    let aggregate = grouped && selected_group == -1;
    let mut first_positions = if aggregate { vec![usize::MAX; n] } else { Vec::new() };
    let mut len = 0;
    for i in 0..n {
        if !contains(&text[offsets[i] as usize..offsets[i + 1] as usize]) {
            continue;
        }
        if grouped {
            let group = groups[i];
            if aggregate {
                let pos = &mut first_positions[group as usize];
                if *pos == usize::MAX {
                    *pos = len;
                    out[len] = i as i32;
                    out[len + 1] = 1;
                    len += 2;
                } else {
                    out[*pos + 1] += 1;
                }
                continue;
            }
            if group != selected_group {
                continue;
            }
        }
        if category == DOWNLOADS && downloaded[i] == 0 {
            continue;
        }
        out[len] = i as i32;
        out[len + 1] = 0;
        len += 2;
    }
    Some(len)
}

#[cfg(test)]
mod utf16_tests {
    use super::*;

    fn projected(
        entries: &[&[u16]],
        groups: &[i32],
        flags: &[u8],
        q: &[u16],
        category: i32,
        group: i32,
    ) -> Vec<i32> {
        let mut text = Vec::new();
        let mut offsets = vec![0];
        for entry in entries {
            text.extend_from_slice(entry);
            offsets.push(text.len() as i32);
        }
        let mut result = vec![-999; 2 * groups.len()];
        let n = project_utf16_v1(&text, &offsets, groups, flags, q, category, group, &mut result).unwrap();
        result.truncate(n);
        result
    }

    #[test]
    fn exact_codeunit_matching_aggregation_and_input_order() {
        // Two matching rows have the same exact group. A different group with
        // the same display ordering remains distinct; isolated surrogate
        // matching has Java String.contains semantics.
        let a = [0x61, 0xd83d, 0xde42, 0x62];
        let b = [0x61, 0xd83d];
        let c = [0x62, 0xde42];
        let entries = [&a[..], &b[..], &c[..], &a[..]];
        let groups = [0, 0, 1, 1];
        let flags = [1, 0, 1, 0];
        assert_eq!(projected(&entries, &groups, &flags, &[0xd83d], ARTISTS, -1), vec![0, 2, 3, 1]);
        assert_eq!(projected(&entries, &groups, &flags, &[0xde42], ARTISTS, 1), vec![2, 0, 3, 0]);
        assert_eq!(projected(&entries, &groups, &flags, &[], DOWNLOADS, -1), vec![0, 0, 2, 0]);
        assert_eq!(projected(&entries, &groups, &flags, &[0x61], ALL, -1), vec![0, 0, 1, 0, 3, 0]);
        assert_eq!(projected(&[], &[], &[], &[], ALBUMS, -1), vec![]);
    }

    #[test]
    fn validation_never_writes_short_or_malformed_output() {
        let mut out = [123; 4];
        assert_eq!(project_utf16_v1(&[0], &[0, 1, 0], &[0, 1], &[1, 1], &[], ALL, -1, &mut out), None);
        assert_eq!(project_utf16_v1(&[0], &[0, 1], &[1], &[1], &[], ALL, -1, &mut out), None);
        assert_eq!(project_utf16_v1(&[0], &[0, 1], &[0], &[2], &[], ALL, -1, &mut out), None);
        assert_eq!(project_utf16_v1(&[0], &[0, 1], &[0], &[1], &[], ALL, -1, &mut out[..1]), None);
        assert_eq!(out, [123; 4]);
    }

    #[test]
    fn overlapping_prefixes_do_not_skip_matches() {
        let a = vec![0x61; 10000];
        let mut pattern = vec![0x61; 100];
        pattern.push(0x62);
        let mut b = a.clone();
        b.push(0x62);
        assert_eq!(projected(&[&a, &b], &[0, 1], &[1, 1], &pattern, ALL, -1), vec![1, 0]);
    }
}
