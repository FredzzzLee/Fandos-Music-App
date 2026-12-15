/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

use std::collections::HashMap;

#[derive(Debug, Clone, PartialEq, uniffi::Record)]
pub struct QrcParsedWord {
    pub text: String,
    pub start_time: f64,
    pub end_time: f64,
}

#[derive(Debug, Clone, PartialEq, uniffi::Record)]
pub struct QrcParsedLine {
    pub text: String,
    pub start_time: f64,
    pub end_time: f64,
    pub words: Vec<QrcParsedWord>,
    pub agent: Option<String>,
    pub agent_name: Option<String>,
}

#[derive(Debug, Clone)]
struct TimedWord {
    text: String,
    start_time_ms: i64,
    duration_ms: i64,
}

struct MutableParsedLine {
    text: String,
    start_time_ms: i64,
    duration_ms: i64,
    words: Vec<TimedWord>,
    agent: Option<String>,
    agent_name: Option<String>,
}

struct TrackMetadata {
    title: Option<String>,
    artist: Option<String>,
}

#[derive(Default)]
struct AgentContext {
    aliases: HashMap<String, String>,
    next_voice_id: usize,
    current_singer: Option<String>,
    current_singer_name: Option<String>,
}

impl AgentContext {
    fn new() -> Self {
        Self {
            aliases: HashMap::new(),
            next_voice_id: 1,
            current_singer: None,
            current_singer_name: None,
        }
    }
}

const METADATA_PREFIXES: &[&str] = &[
    "词",
    "作词",
    "曲",
    "作曲",
    "编曲",
    "和声",
    "混音",
    "吉他",
    "制作人",
    "演唱",
    "原唱",
    "翻唱",
    "后期",
    "和音",
    "录音",
    "策划",
    "伴奏",
    "美工",
    "海报",
    "旁白",
    "writtenby",
    "producedby",
    "composedby",
    "arrangedby",
    "mixing",
    "mastering",
    "vocal",
    "vocals",
    "guitar",
    "bass",
    "drums",
    "producer",
    "lyricist",
    "composer",
    "arranger",
    "lyricsby",
];

fn contains_ascii_ignore_case(haystack: &str, needle: &str) -> bool {
    if needle.len() > haystack.len() {
        return false;
    }
    let h = haystack.as_bytes();
    let n = needle.as_bytes();
    h.windows(n.len()).any(|w| w.eq_ignore_ascii_case(n))
}

fn find_lyric_content_attr_start(content: &str) -> Option<usize> {
    let bytes = content.as_bytes();
    let needle = b"lyriccontent";
    let mut i = 0;
    while i + needle.len() < bytes.len() {
        if bytes[i..i + needle.len()].eq_ignore_ascii_case(needle) {
            let mut j = i + needle.len();
            while j < bytes.len() && bytes[j].is_ascii_whitespace() {
                j += 1;
            }
            if j < bytes.len() && bytes[j] == b'=' {
                j += 1;
                while j < bytes.len() && bytes[j].is_ascii_whitespace() {
                    j += 1;
                }
                if j < bytes.len() && bytes[j] == b'"' {
                    return Some(j + 1);
                }
            }
        }
        i += 1;
    }
    None
}

fn unescape_xml(value: &str) -> String {
    value
        .replace("&quot;", "\"")
        .replace("&apos;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&amp;", "&")
}

fn extract_lyric_content(content: &str) -> String {
    let Some(start) = find_lyric_content_attr_start(content) else {
        return content.to_string();
    };
    let Some(rel_end) = content[start..].find('"') else {
        return content.to_string();
    };
    unescape_xml(&content[start..start + rel_end])
}

/// Parses `[start,duration]body` at the start of `line`.
fn parse_line_timing(line: &str) -> Option<(i64, i64, &str)> {
    let rest = line.strip_prefix('[')?;
    let comma = rest.find(',')?;
    let start_str = &rest[..comma];
    if start_str.is_empty() || start_str.len() > 8 || !start_str.bytes().all(|b| b.is_ascii_digit())
    {
        return None;
    }
    let after_comma = &rest[comma + 1..];
    let close = after_comma.find(']')?;
    let dur_str = &after_comma[..close];
    if dur_str.is_empty() || dur_str.len() > 8 || !dur_str.bytes().all(|b| b.is_ascii_digit()) {
        return None;
    }
    let start_ms = start_str.parse::<i64>().ok()?;
    let dur_ms = dur_str.parse::<i64>().ok()?;
    let body = &after_comma[close + 1..];
    Some((start_ms, dur_ms, body))
}

/// Parses `(start,duration[,extra])` at the start of `s`, returning `(start, dur, bytes_consumed)`.
fn parse_paren_timing(s: &str) -> Option<(i64, i64, usize)> {
    let bytes = s.as_bytes();
    if bytes.first() != Some(&b'(') {
        return None;
    }
    let close_rel = s[1..].find(')')?;
    let inner = &s[1..1 + close_rel];
    let mut parts = inner.split(',');
    let p1 = parts.next()?;
    let p2 = parts.next()?;
    let p3 = parts.next();
    if parts.next().is_some() {
        return None;
    }
    if p1.is_empty() || p1.len() > 8 || !p1.bytes().all(|b| b.is_ascii_digit()) {
        return None;
    }
    if p2.is_empty() || p2.len() > 8 || !p2.bytes().all(|b| b.is_ascii_digit()) {
        return None;
    }
    if let Some(extra) = p3 {
        if extra.is_empty() || extra.len() > 8 || !extra.bytes().all(|b| b.is_ascii_digit()) {
            return None;
        }
    }
    let start_ms = p1.parse::<i64>().ok()?;
    let dur_ms = p2.parse::<i64>().ok()?;
    Some((start_ms, dur_ms, close_rel + 2))
}

fn contains_word_timing(body: &str) -> bool {
    let mut idx = 0;
    let bytes = body.as_bytes();
    while idx < bytes.len() {
        if bytes[idx] == b'(' && parse_paren_timing(&body[idx..]).is_some() {
            return true;
        }
        idx += 1;
    }
    false
}

fn extract_word_timings(body: &str) -> Vec<TimedWord> {
    let mut words = Vec::new();
    let mut text_start = 0;
    let mut idx = 0;
    let bytes = body.as_bytes();
    while idx < bytes.len() {
        if bytes[idx] == b'(' {
            if let Some((start_ms, dur_ms, consumed)) = parse_paren_timing(&body[idx..]) {
                let text = &body[text_start..idx];
                if !text.is_empty() {
                    words.push(TimedWord {
                        text: text.to_string(),
                        start_time_ms: start_ms,
                        duration_ms: dur_ms,
                    });
                }
                idx += consumed;
                text_start = idx;
                continue;
            }
        }
        idx += 1;
    }
    words
}

fn parse_metadata_tag(line: &str) -> Option<(&str, &str)> {
    let inner = line.strip_prefix('[')?.strip_suffix(']')?;
    let colon = inner.find(':')?;
    let key = &inner[..colon];
    if key.is_empty() || !key.bytes().all(|b| b.is_ascii_alphabetic()) {
        return None;
    }
    Some((key, &inner[colon + 1..]))
}

pub fn is_qrc(content: &str) -> bool {
    if contains_ascii_ignore_case(content, "<QrcInfos")
        || contains_ascii_ignore_case(content, "LyricContent=")
    {
        return true;
    }
    content.lines().any(|line| {
        parse_line_timing(line.trim()).is_some_and(|(_, _, body)| contains_word_timing(body))
    })
}

pub fn has_word_timings(content: &str) -> bool {
    let lyric_content = extract_lyric_content(content);
    lyric_content.lines().any(|line| {
        parse_line_timing(line.trim()).is_some_and(|(_, _, body)| contains_word_timing(body))
    })
}

fn read_metadata(content: &str) -> TrackMetadata {
    let mut title = None;
    let mut artist = None;
    for line in content.lines() {
        if let Some((key, val)) = parse_metadata_tag(line.trim()) {
            let trimmed = val.trim();
            if trimmed.is_empty() {
                continue;
            }
            if key.eq_ignore_ascii_case("ti") {
                title = Some(trimmed.to_string());
            } else if key.eq_ignore_ascii_case("ar") {
                artist = Some(trimmed.to_string());
            }
        }
    }
    TrackMetadata { title, artist }
}

fn normalize_for_comparison(value: &str) -> String {
    value
        .to_lowercase()
        .chars()
        .filter(|c| c.is_alphanumeric())
        .collect()
}

fn is_metadata_prefix(value: &str) -> bool {
    let normalized = normalize_for_comparison(value);
    METADATA_PREFIXES.contains(&normalized.as_str())
        || normalized.ends_with('词')
        || normalized.ends_with('曲')
        || normalized.ends_with('声')
        || normalized.ends_with('音')
}

fn is_metadata_line(line: &MutableParsedLine, metadata: &TrackMetadata) -> bool {
    let normalized_text = normalize_for_comparison(&line.text);
    let normalized_title = metadata
        .title
        .as_deref()
        .map(normalize_for_comparison)
        .unwrap_or_default();
    let normalized_artist = metadata
        .artist
        .as_deref()
        .map(normalize_for_comparison)
        .unwrap_or_default();

    if !normalized_title.is_empty()
        && normalized_text.contains(&normalized_title)
        && (normalized_artist.is_empty() || normalized_text.contains(&normalized_artist))
    {
        return true;
    }
    if !normalized_artist.is_empty() && normalized_text == normalized_artist {
        return true;
    }
    if line.words.len() > 2 {
        let first_dur = line.words[0].duration_ms;
        return line
            .words
            .iter()
            .all(|w| (w.duration_ms - first_dur).abs() < 10);
    }
    false
}

fn remove_character_prefix(words: &mut Vec<TimedWord>, character_count: usize) {
    let mut remaining = character_count;
    let mut retained = Vec::new();
    for word in words.drain(..) {
        let char_len = word.text.chars().count();
        if remaining >= char_len {
            remaining -= char_len;
        } else if remaining > 0 {
            let dropped: String = word.text.chars().skip(remaining).collect();
            let retained_text = dropped.trim_start().to_string();
            remaining = 0;
            if !retained_text.is_empty() {
                retained.push(TimedWord {
                    text: retained_text,
                    start_time_ms: word.start_time_ms,
                    duration_ms: word.duration_ms,
                });
            }
        } else {
            retained.push(word);
        }
    }
    while retained
        .first()
        .is_some_and(|w| w.text.trim().is_empty())
    {
        retained.remove(0);
    }
    if let Some(first) = retained.first_mut() {
        first.text = first.text.trim_start().to_string();
    }
    *words = retained;
}

fn update_line_timing(line: &mut MutableParsedLine) {
    let (Some(first), Some(last)) = (line.words.first(), line.words.last()) else {
        return;
    };
    line.start_time_ms = first.start_time_ms;
    line.duration_ms = (last.start_time_ms + last.duration_ms - first.start_time_ms).max(0);
}

fn extract_singer(
    line: &mut MutableParsedLine,
    context: &mut AgentContext,
    is_first_few_lines: bool,
    metadata: &TrackMetadata,
) -> bool {
    if is_first_few_lines && is_metadata_line(line, metadata) {
        return false;
    }

    let colon_char_idx = line.text.chars().position(|c| c == ':' || c == '：');
    let Some(colon_idx) = colon_char_idx else {
        line.agent = context.current_singer.clone();
        line.agent_name = context.current_singer_name.clone();
        return true;
    };

    let singer_name: String = line.text.chars().take(colon_idx).collect();
    let singer_name = singer_name.trim().to_string();
    if is_metadata_prefix(&singer_name) {
        return false;
    }
    if singer_name.is_empty() || singer_name.chars().count() > 30 {
        line.agent = context.current_singer.clone();
        line.agent_name = context.current_singer_name.clone();
        return true;
    }

    let agent = context
        .aliases
        .entry(singer_name.clone())
        .or_insert_with(|| {
            let upper = singer_name.to_uppercase();
            if upper == "合" || upper == "ALL" || upper == "合唱" {
                "v1000".to_string()
            } else {
                let id = format!("v{}", context.next_voice_id);
                context.next_voice_id += 1;
                id
            }
        })
        .clone();

    context.current_singer = Some(agent.clone());
    context.current_singer_name = Some(singer_name.clone());

    remove_character_prefix(&mut line.words, colon_idx + 1);
    line.text = line
        .words
        .iter()
        .map(|w| w.text.as_str())
        .collect::<String>()
        .trim()
        .to_string();
    if line.text.is_empty() || line.words.is_empty() {
        return false;
    }

    line.agent = Some(agent);
    line.agent_name = Some(singer_name);
    update_line_timing(line);
    true
}

pub fn parse_qrc(content: &str) -> Vec<QrcParsedLine> {
    let lyric_content = extract_lyric_content(content);
    let metadata = read_metadata(&lyric_content);
    let mut context = AgentContext::new();
    let mut parsed_lines: Vec<MutableParsedLine> = Vec::new();

    for raw_line in lyric_content.lines() {
        let trimmed = raw_line.trim();
        if trimmed.is_empty() || parse_metadata_tag(trimmed).is_some() {
            continue;
        }

        let Some((line_start_ms, line_dur_ms, body)) = parse_line_timing(trimmed) else {
            continue;
        };
        let words = extract_word_timings(body);
        if words.is_empty() {
            continue;
        }

        let text: String = words.iter().map(|w| w.text.as_str()).collect();
        let mut parsed_line = MutableParsedLine {
            text,
            start_time_ms: line_start_ms,
            duration_ms: line_dur_ms,
            words,
            agent: None,
            agent_name: None,
        };

        if extract_singer(
            &mut parsed_line,
            &mut context,
            parsed_lines.len() < 5,
            &metadata,
        ) {
            parsed_lines.push(parsed_line);
        }
    }

    let len = parsed_lines.len();
    let mut result = Vec::with_capacity(len);
    for index in 0..len {
        let line = &parsed_lines[index];
        let next_line_start_ms = parsed_lines.get(index + 1).map(|l| l.start_time_ms);
        let fallback_line_end_ms = line
            .words
            .last()
            .map(|w| w.start_time_ms + w.duration_ms)
            .or(next_line_start_ms)
            .unwrap_or(line.start_time_ms);

        let line_end_ms = if line.duration_ms > 0 {
            line.start_time_ms + line.duration_ms
        } else if let Some(next_start) = next_line_start_ms {
            next_start
        } else {
            fallback_line_end_ms
        }
        .max(line.start_time_ms);

        let mut parsed_words = Vec::with_capacity(line.words.len());
        for (word_idx, word) in line.words.iter().enumerate() {
            let next_word_start_ms = line.words.get(word_idx + 1).map(|w| w.start_time_ms);
            let word_end_ms = if word.duration_ms > 0 {
                word.start_time_ms + word.duration_ms
            } else if let Some(next_start) = next_word_start_ms {
                next_start
            } else {
                line_end_ms
            }
            .max(word.start_time_ms);

            parsed_words.push(QrcParsedWord {
                text: word.text.clone(),
                start_time: word.start_time_ms as f64 / 1000.0,
                end_time: word_end_ms as f64 / 1000.0,
            });
        }

        result.push(QrcParsedLine {
            text: line.text.trim().to_string(),
            start_time: line.start_time_ms as f64 / 1000.0,
            end_time: line_end_ms as f64 / 1000.0,
            words: parsed_words,
            agent: line.agent.clone(),
            agent_name: line.agent_name.clone(),
        });
    }
    result
}
