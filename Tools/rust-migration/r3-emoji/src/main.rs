use std::io::{self, BufRead, Write};
use yumi_emoji_candidate::{parse, Parsed};
fn hex(s: &str) -> Vec<u16> {
    assert!(s.len()%4==0);
    (0..s.len()).step_by(4).map(|i|u16::from_str_radix(&s[i..i+4],16).unwrap()).collect()
}
fn canonical(p: Parsed) -> String {
    use std::fmt::Write as _;
    let mut out = p.emoji_only.map_or_else(||"-".into(),|n|n.to_string());
    for r in p.ranges {
        write!(&mut out, "|{}:{}:",r.start,r.end).unwrap();
        for c in r.code { write!(&mut out,"{:04x}",c).unwrap(); }
    }
    out
}
fn main() {
    let stdin=io::stdin();
    let mut lines=stdin.lock().lines();
    let mut table=[false;65536];
    for c in hex(&lines.next().unwrap().unwrap()) { table[c as usize] = true; }
    let mut stdout = io::BufWriter::new(io::stdout().lock());
    for row in lines {
        let row=row.unwrap();
        let (a,b)=row.split_once(' ').unwrap();
        let n = if a == "-" { None } else {Some(a.parse().unwrap())};
        writeln!(stdout,"{}",canonical(parse(&hex(b),n,&table))).unwrap();
    }
}
