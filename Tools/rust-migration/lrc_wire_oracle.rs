// Standalone adapter for an actual Java-vs-Rust differential, no Android/JNI.
// Input/output framing is big endian; payload itself is little-endian LRC1.
#[allow(dead_code)]
#[path = "../../TMessagesProj/jni/yumi-core/src/lrc.rs"]
mod lrc;

use std::io::{self, Read, Write};

fn run() -> io::Result<()> {
    let mut input = io::stdin().lock();
    let mut output = io::stdout().lock();
    loop {
        let mut frame = [0u8; 4];
        if input.read_exact(&mut frame).is_err() {
            break;
        }
        let len = u32::from_be_bytes(frame) as usize;
        if len > 1024 * 1024 {
            return Err(io::Error::new(io::ErrorKind::InvalidData, "oversized frame"));
        }
        let mut bytes = vec![0; len];
        input.read_exact(&mut bytes)?;
        if let Some(wire) = lrc::parse_wire(&bytes, 4 * 1024 * 1024) {
            output.write_all(&(wire.len() as u32).to_be_bytes())?;
            output.write_all(&wire)?;
        } else {
            output.write_all(&u32::MAX.to_be_bytes())?;
        }
        output.flush()?;
    }
    Ok(())
}

fn main() -> io::Result<()> { run() }
