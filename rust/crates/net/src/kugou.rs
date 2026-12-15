/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

use base64::engine::general_purpose::STANDARD as BASE64_STANDARD;
use base64::Engine;
use reqwest::blocking::Client;
use serde::Deserialize;

use crate::NetError;

const PAGE_SIZE: i32 = 8;
const HEAD_CUT_LIMIT: usize = 30;
const DURATION_TOLERANCE: i32 = 8;

#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct KuGouKeyword {
    pub title: String,
    pub artist: String,
}

#[derive(Debug, Deserialize)]
struct SearchSongResponse {
    data: SearchSongData,
}

#[derive(Debug, Deserialize)]
struct SearchSongData {
    info: Vec<SearchSongInfo>,
}

#[derive(Debug, Deserialize)]
struct SearchSongInfo {
    duration: i32,
    hash: String,
}

#[derive(Debug, Deserialize)]
struct SearchLyricsResponse {
    candidates: Vec<LyricsCandidate>,
}

#[derive(Debug, Deserialize)]
struct LyricsCandidate {
    id: i64,
    accesskey: String,
}

#[derive(Debug, Deserialize)]
struct DownloadLyricsResponse {
    content: String,
}

fn strip_bracketed_greedy(input: &str, open: char, close: char) -> String {
    if let (Some(start), Some(end)) = (input.find(open), input.rfind(close)) {
        if start < end {
            let mut out = String::with_capacity(input.len());
            out.push_str(&input[..start]);
            out.push_str(&input[end + close.len_utf8()..]);
            return out;
        }
    }
    input.to_string()
}

fn normalize_title(title: &str) -> String {
    let mut s = strip_bracketed_greedy(title, '(', ')');
    s = strip_bracketed_greedy(&s, '（', '）');
    s = strip_bracketed_greedy(&s, '「', '」');
    s = strip_bracketed_greedy(&s, '『', '』');
    s = strip_bracketed_greedy(&s, '<', '>');
    s = strip_bracketed_greedy(&s, '《', '》');
    s = strip_bracketed_greedy(&s, '〈', '〉');
    s = strip_bracketed_greedy(&s, '＜', '＞');
    s
}

fn normalize_artist(artist: &str) -> String {
    let mut s = artist
        .replace(", ", "、")
        .replace(" & ", "、")
        .replace('.', "")
        .replace('和', "、");
    s = strip_bracketed_greedy(&s, '(', ')');
    s = strip_bracketed_greedy(&s, '（', '）');
    s
}

pub fn generate_keyword(title: &str, artist: &str) -> KuGouKeyword {
    KuGouKeyword {
        title: normalize_title(title),
        artist: normalize_artist(artist),
    }
}

/// Matches `\[\d\d:\d\d\.\d{2,3}\].*`
fn is_accepted_lrc_line(line: &str) -> bool {
    let bytes = line.as_bytes();
    if bytes.len() < 10 {
        return false;
    }
    if bytes[0] != b'['
        || !bytes[1].is_ascii_digit()
        || !bytes[2].is_ascii_digit()
        || bytes[3] != b':'
        || !bytes[4].is_ascii_digit()
        || !bytes[5].is_ascii_digit()
        || bytes[6] != b'.'
        || !bytes[7].is_ascii_digit()
        || !bytes[8].is_ascii_digit()
    {
        return false;
    }
    if bytes[9] == b']' {
        return true;
    }
    bytes.len() >= 11 && bytes[9].is_ascii_digit() && bytes[10] == b']'
}

/// Matches `.+].+[:：].+`
fn is_banned_metadata_line(line: &str) -> bool {
    let Some(close_bracket) = line.find(']') else {
        return false;
    };
    if close_bracket == 0 {
        return false;
    }
    let after_bracket = &line[close_bracket + 1..];
    let Some(colon_offset) = after_bracket.find([':', '：']) else {
        return false;
    };
    if colon_offset == 0 {
        return false;
    }
    let colon_len = after_bracket[colon_offset..]
        .chars()
        .next()
        .map(char::len_utf8)
        .unwrap_or(1);
    colon_offset + colon_len < after_bracket.len()
}

pub fn normalize_lyrics(raw: &str) -> String {
    let replaced = raw.replace("&apos;", "'");
    let lines: Vec<&str> = replaced
        .lines()
        .filter(|line| is_accepted_lrc_line(line))
        .collect();
    if lines.is_empty() {
        return String::new();
    }

    let last_index = lines.len() - 1;
    let mut head_cut = 0;
    let head_start = HEAD_CUT_LIMIT.min(last_index);
    for i in (0..=head_start).rev() {
        if is_banned_metadata_line(lines[i]) {
            head_cut = i + 1;
            break;
        }
    }

    let filtered = &lines[head_cut.min(lines.len())..];
    if filtered.is_empty() {
        return String::new();
    }

    let mut tail_cut = 0;
    let tail_limit = lines.len().saturating_sub(HEAD_CUT_LIMIT).min(last_index);
    for i in (0..=tail_limit).rev() {
        if is_banned_metadata_line(lines[last_index - i]) {
            tail_cut = i + 1;
            break;
        }
    }

    let keep_len = filtered.len().saturating_sub(tail_cut);
    filtered[..keep_len].join("\n")
}

fn decode_and_normalize(encoded: &str) -> Result<String, NetError> {
    let bytes = BASE64_STANDARD
        .decode(encoded.trim())
        .map_err(|e| NetError::Parse { msg: e.to_string() })?;
    let raw = String::from_utf8(bytes).map_err(|e| NetError::Parse { msg: e.to_string() })?;
    Ok(normalize_lyrics(&raw))
}

fn search_songs(client: &Client, keyword: &KuGouKeyword) -> Result<SearchSongResponse, NetError> {
    let kw = format!("{} - {}", keyword.title, keyword.artist);
    let resp = client
        .get("https://mobileservice.kugou.com/api/v3/search/song")
        .query(&[
            ("version", "9108"),
            ("plat", "0"),
            ("pagesize", &PAGE_SIZE.to_string()),
            ("showtype", "0"),
            ("keyword", &kw),
        ])
        .send()
        .map_err(|e| NetError::Network { msg: e.to_string() })?;

    if !resp.status().is_success() {
        return Err(NetError::Network {
            msg: format!("HTTP {}", resp.status()),
        });
    }
    resp.json::<SearchSongResponse>()
        .map_err(|e| NetError::Parse { msg: e.to_string() })
}

fn search_lyrics_by_hash(client: &Client, hash: &str) -> Result<SearchLyricsResponse, NetError> {
    let resp = client
        .get("https://lyrics.kugou.com/search")
        .query(&[
            ("ver", "1"),
            ("man", "yes"),
            ("client", "pc"),
            ("hash", hash),
        ])
        .send()
        .map_err(|e| NetError::Network { msg: e.to_string() })?;

    if !resp.status().is_success() {
        return Err(NetError::Network {
            msg: format!("HTTP {}", resp.status()),
        });
    }
    resp.json::<SearchLyricsResponse>()
        .map_err(|e| NetError::Parse { msg: e.to_string() })
}

fn search_lyrics_by_keyword(
    client: &Client,
    keyword: &KuGouKeyword,
    duration: i32,
) -> Result<SearchLyricsResponse, NetError> {
    let kw = format!("{} - {}", keyword.title, keyword.artist);
    let mut req = client
        .get("https://lyrics.kugou.com/search")
        .query(&[("ver", "1"), ("man", "yes"), ("client", "pc"), ("keyword", &kw)]);
    if duration != -1 {
        let dur_ms = (duration * 1000).to_string();
        req = req.query(&[("duration", dur_ms)]);
    }
    let resp = req
        .send()
        .map_err(|e| NetError::Network { msg: e.to_string() })?;

    if !resp.status().is_success() {
        return Err(NetError::Network {
            msg: format!("HTTP {}", resp.status()),
        });
    }
    resp.json::<SearchLyricsResponse>()
        .map_err(|e| NetError::Parse { msg: e.to_string() })
}

fn download_lyrics(
    client: &Client,
    id: i64,
    access_key: &str,
) -> Result<DownloadLyricsResponse, NetError> {
    let id_str = id.to_string();
    let resp = client
        .get("https://lyrics.kugou.com/download")
        .query(&[
            ("fmt", "lrc"),
            ("charset", "utf8"),
            ("client", "pc"),
            ("ver", "1"),
            ("id", &id_str),
            ("accesskey", access_key),
        ])
        .send()
        .map_err(|e| NetError::Network { msg: e.to_string() })?;

    if !resp.status().is_success() {
        return Err(NetError::Network {
            msg: format!("HTTP {}", resp.status()),
        });
    }
    resp.json::<DownloadLyricsResponse>()
        .map_err(|e| NetError::Parse { msg: e.to_string() })
}

pub fn get_lyrics(
    client: &Client,
    title: &str,
    artist: &str,
    duration: i32,
) -> Result<String, NetError> {
    let keyword = generate_keyword(title, artist);
    let songs = search_songs(client, &keyword)?;
    for song in songs.data.info {
        if duration == -1 || (song.duration - duration).abs() <= DURATION_TOLERANCE {
            if let Some(candidate) = search_lyrics_by_hash(client, &song.hash)?
                .candidates
                .into_iter()
                .next()
            {
                let dl = download_lyrics(client, candidate.id, &candidate.accesskey)?;
                return decode_and_normalize(&dl.content);
            }
        }
    }

    if let Some(candidate) = search_lyrics_by_keyword(client, &keyword, duration)?
        .candidates
        .into_iter()
        .next()
    {
        let dl = download_lyrics(client, candidate.id, &candidate.accesskey)?;
        return decode_and_normalize(&dl.content);
    }

    Err(NetError::Unavailable)
}

pub fn get_all_lyrics(
    client: &Client,
    title: &str,
    artist: &str,
    duration: i32,
) -> Result<Vec<String>, NetError> {
    let keyword = generate_keyword(title, artist);
    let mut results = Vec::new();

    for song in search_songs(client, &keyword)?.data.info {
        if duration == -1 || (song.duration - duration).abs() <= DURATION_TOLERANCE {
            if let Some(candidate) = search_lyrics_by_hash(client, &song.hash)?
                .candidates
                .into_iter()
                .next()
            {
                let dl = download_lyrics(client, candidate.id, &candidate.accesskey)?;
                results.push(decode_and_normalize(&dl.content)?);
            }
        }
    }

    for candidate in search_lyrics_by_keyword(client, &keyword, duration)?.candidates {
        let dl = download_lyrics(client, candidate.id, &candidate.accesskey)?;
        results.push(decode_and_normalize(&dl.content)?);
    }

    Ok(results)
}
