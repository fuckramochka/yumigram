//! Isolated music-library projection candidate based on `MusicLibraryFilter`.
//! Not linked into the Android app. Java `Locale.ROOT` Unicode behavior must
//! still be checked with a shared cross-language oracle before integration.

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
