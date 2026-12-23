//! Audio metadata, hi-res properties, cover art, and embedded lyrics parser (`lofty`).

use std::fs::File;
use std::io::BufReader;

use lofty::config::ParseOptions;
use lofty::file::{AudioFile, TaggedFileExt};
use lofty::probe::Probe;
use lofty::tag::Accessor;
use serde::Serialize;

#[derive(Serialize, Default)]
pub struct TrackMeta {
    pub title: Option<String>,
    pub artist: Option<String>,
    pub album: Option<String>,
    pub duration_ms: u64,
    pub sample_rate: Option<u32>,
    pub channels: Option<u8>,
    pub bit_depth: Option<u8>,
    pub mime: Option<String>,
    pub lyrics: Option<String>,
    /// Raw JPEG/PNG bytes are returned separately via [read_cover].
    pub cover_len: usize,
}

/// Parses metadata, hi-res audio properties, and embedded lyrics from a file path.
pub fn parse_path(path: &str) -> TrackMeta {
    let mut meta = TrackMeta::default();
    let file = match File::open(path) {
        Ok(f) => f,
        Err(_) => return meta,
    };
    let probe = match Probe::new(BufReader::new(file))
        .options(ParseOptions::new().read_properties(true))
        .guess_file_type()
    {
        Ok(p) => p,
        Err(_) => return meta,
    };
    let tagged = match probe.read() {
        Ok(t) => t,
        Err(_) => return meta,
    };

    if let Some(tag) = tagged.primary_tag().or_else(|| tagged.first_tag()) {
        meta.title = tag
            .title()
            .map(|s| s.trim().to_string())
            .filter(|s| !s.is_empty());
        meta.artist = tag
            .artist()
            .map(|s| s.trim().to_string())
            .filter(|s| !s.is_empty());
        meta.album = tag
            .album()
            .map(|s| s.trim().to_string())
            .filter(|s| !s.is_empty());
        if let Some(pic) = tag.pictures().first() {
            meta.cover_len = pic.data().len();
            meta.mime = pic.mime_type().map(|m| m.to_string());
        }
        for item in tag.items() {
            let key_dbg = format!("{:?}", item.key()).to_ascii_uppercase();
            if key_dbg.contains("LYRIC") || key_dbg.contains("USLT") || key_dbg.contains("SYLT") {
                if let Some(text) = item.value().text() {
                    let trimmed = text.trim();
                    if !trimmed.is_empty() {
                        meta.lyrics = Some(trimmed.to_string());
                        break;
                    }
                }
            }
        }
    }

    let props = tagged.properties();
    meta.duration_ms = props.duration().as_millis() as u64;
    meta.sample_rate = props.sample_rate();
    meta.channels = props.channels();
    meta.bit_depth = props.bit_depth();
    meta
}

/// Returns the metadata as a JSON string for Kotlin, or an empty object on failure.
pub fn parse_path_json(path: &str) -> String {
    let meta = parse_path(path);
    serde_json::to_string(&meta).unwrap_or_else(|_| "{}".to_string())
}

/// Returns embedded cover art bytes (empty when none).
pub fn read_cover(path: &str) -> Vec<u8> {
    let file = match File::open(path) {
        Ok(f) => f,
        Err(_) => return Vec::new(),
    };
    let probe = match Probe::new(BufReader::new(file)).guess_file_type() {
        Ok(p) => p,
        Err(_) => return Vec::new(),
    };
    let tagged = match probe.read() {
        Ok(t) => t,
        Err(_) => return Vec::new(),
    };
    tagged
        .primary_tag()
        .or_else(|| tagged.first_tag())
        .and_then(|tag| tag.pictures().first().map(|p| p.data().to_vec()))
        .unwrap_or_default()
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn missing_file_returns_defaults() {
        let meta = parse_path("/nonexistent/file.mp3");
        assert_eq!(meta.duration_ms, 0);
        assert!(meta.title.is_none());
        assert!(meta.lyrics.is_none());
        assert!(parse_path_json("/nonexistent/file.mp3").contains("\"duration_ms\":0"));
        assert!(read_cover("/nonexistent/file.mp3").is_empty());
    }
}
