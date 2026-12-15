/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

use std::collections::{HashMap, HashSet};

use roxmltree::{Document, Node};

const MILLIS_PER_SECOND: f64 = 1000.0;
const DEFAULT_FINAL_LINE_DURATION_MS: i64 = 4000;
const SUPPLEMENTARY_ROLES: &[&str] = &["x-bg", "x-translation", "x-roman"];
const AGENT_NAME_TYPE_PRIORITY: &[&str] = &["full", "alias", "given", "family", "other"];
const KNOWN_NAMESPACES: &[(&str, &str)] = &[
    ("ttm", "http://www.w3.org/ns/ttml#metadata"),
    ("tts", "http://www.w3.org/ns/ttml#styling"),
    ("ttp", "http://www.w3.org/ns/ttml#parameter"),
    ("itunes", "http://music.apple.com/lyric-ttml-internal"),
    ("amll", "http://www.example.com/ns/amll"),
    ("composer", "http://composer.boidu.dev/ttml"),
];

#[derive(Debug, Clone, Copy, PartialEq, Eq, uniffi::Enum)]
pub enum TtmlTimingMode {
    Word,
    Line,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, uniffi::Enum)]
pub enum TtmlAgentType {
    Person,
    Character,
    Group,
    Organization,
    Other,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, uniffi::Record)]
pub struct TtmlTimeRange {
    pub start_ms: i64,
    pub end_ms: i64,
}

#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct TtmlSegment {
    pub text: String,
    pub timing: Option<TtmlTimeRange>,
}

#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct TtmlTrack {
    pub text: String,
    pub language: Option<String>,
    pub segments: Vec<TtmlSegment>,
}

#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct TtmlAgent {
    pub id: String,
    pub name: Option<String>,
    pub agent_type: TtmlAgentType,
    pub order: i32,
}

#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct TtmlLine {
    pub key: Option<String>,
    pub source_order: i32,
    pub timing: TtmlTimeRange,
    pub text: String,
    pub main: TtmlTrack,
    pub backgrounds: Vec<TtmlTrack>,
    pub translations: Vec<TtmlTrack>,
    pub romanizations: Vec<TtmlTrack>,
    pub agents: Vec<TtmlAgent>,
}

#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct TtmlDocument {
    pub language: Option<String>,
    pub timing_mode: TtmlTimingMode,
    pub agents: Vec<TtmlAgent>,
    pub lines: Vec<TtmlLine>,
}

#[derive(Debug, Clone, PartialEq, uniffi::Record)]
pub struct TtmlParsedWord {
    pub text: String,
    pub start_time: f64,
    pub end_time: f64,
    pub is_background: bool,
}

#[derive(Debug, Clone, PartialEq, uniffi::Record)]
pub struct TtmlParsedLine {
    pub text: String,
    pub start_time: f64,
    pub end_time: f64,
    pub words: Vec<TtmlParsedWord>,
    pub is_background: bool,
    pub agent: Option<String>,
    pub provider_romanized_text: Option<String>,
    pub provider_romanized_words: Option<Vec<String>>,
    pub provider_romanized_language: Option<String>,
    pub provider_translation_text: Option<String>,
}

#[derive(Debug, thiserror::Error, uniffi::Error)]
pub enum TtmlParseError {
    #[error("Malformed XML")]
    MalformedXml,
    #[error("Unsafe XML")]
    UnsafeXml,
    #[error("Missing lines")]
    MissingLines,
    #[error("Invalid timing")]
    InvalidTiming,
}

#[derive(Clone, Copy)]
struct TimingContext {
    tick_rate: f64,
    frame_rate: f64,
}

#[derive(Clone)]
struct RawSegment {
    text: String,
    begin_ms: Option<i64>,
    end_ms: Option<i64>,
    duration_ms: Option<i64>,
}

#[derive(Clone)]
struct RawTrack {
    text: String,
    language: Option<String>,
    segments: Vec<RawSegment>,
    begin_ms: Option<i64>,
    end_ms: Option<i64>,
    duration_ms: Option<i64>,
}

struct RawLine {
    key: Option<String>,
    source_order: i32,
    begin_ms: Option<i64>,
    end_ms: Option<i64>,
    duration_ms: Option<i64>,
    agent_ids: Vec<String>,
    main: RawTrack,
    backgrounds: Vec<RawTrack>,
    translations: Vec<RawTrack>,
    romanizations: Vec<RawTrack>,
}

struct AgentDeclaration {
    id: String,
    name: Option<String>,
    actor_agent_id: Option<String>,
    agent_type: TtmlAgentType,
}

struct ParagraphContent {
    main: RawTrack,
    backgrounds: Vec<RawTrack>,
    translations: Vec<RawTrack>,
    romanizations: Vec<RawTrack>,
}

struct TrackBuilder {
    language: Option<String>,
    text: String,
    segments: Vec<RawSegment>,
    pending_prefix: String,
}

impl TrackBuilder {
    fn new(language: Option<String>) -> Self {
        Self {
            language,
            text: String::new(),
            segments: Vec::new(),
            pending_prefix: String::new(),
        }
    }

    fn append_segment(&mut self, mut segment: RawSegment) {
        let original_text = segment.text.clone();
        if !self.pending_prefix.is_empty() {
            let mut combined = String::with_capacity(self.pending_prefix.len() + segment.text.len());
            combined.push_str(&self.pending_prefix);
            combined.push_str(&segment.text);
            segment.text = combined;
            self.pending_prefix.clear();
        }
        self.segments.push(segment);
        self.text.push_str(&original_text);
    }

    fn append_inter_span_text(&mut self, value: &str) {
        let content = if value.contains('\n') || value.contains('\r') {
            let trimmed = value.trim();
            if trimmed.is_empty() {
                return;
            }
            trimmed
        } else {
            if value.is_empty() {
                return;
            }
            value
        };

        if let Some(previous) = self.segments.last_mut() {
            previous.text.push_str(content);
        } else {
            self.pending_prefix.push_str(content);
        }
        self.text.push_str(content);
    }

    fn build(self, begin_ms: Option<i64>, end_ms: Option<i64>, duration_ms: Option<i64>) -> RawTrack {
        RawTrack {
            text: self.text,
            language: self.language,
            segments: self.segments,
            begin_ms,
            end_ms,
            duration_ms,
        }
    }
}

fn contains_unsafe_xml(source: &str) -> bool {
    let bytes = source.as_bytes();
    let mut i = 0;
    while i + 2 < bytes.len() {
        if bytes[i] == b'<' && bytes[i + 1] == b'!' {
            let mut j = i + 2;
            while j < bytes.len() && bytes[j].is_ascii_whitespace() {
                j += 1;
            }
            if j + 7 <= bytes.len() && bytes[j..j + 7].eq_ignore_ascii_case(b"doctype") {
                let after = bytes.get(j + 7).copied().unwrap_or(b' ');
                if !after.is_ascii_alphanumeric() && after != b'_' {
                    return true;
                }
            }
            if j + 6 <= bytes.len() && bytes[j..j + 6].eq_ignore_ascii_case(b"entity") {
                let after = bytes.get(j + 6).copied().unwrap_or(b' ');
                if !after.is_ascii_alphanumeric() && after != b'_' {
                    return true;
                }
            }
        }
        i += 1;
    }
    false
}

fn has_prefixed_name(source: &str, prefix: &str) -> bool {
    let mut search_from = 0;
    while let Some(pos) = source[search_from..].find(':') {
        let abs_colon = search_from + pos;
        if abs_colon >= prefix.len() {
            let candidate_start = abs_colon - prefix.len();
            let before_ok = candidate_start == 0
                || !source.as_bytes()[candidate_start - 1].is_ascii_alphanumeric()
                    && source.as_bytes()[candidate_start - 1] != b'_';
            let after_ok = source
                .as_bytes()
                .get(abs_colon + 1)
                .is_some_and(|b| b.is_ascii_alphabetic() || *b == b'_');
            if before_ok
                && after_ok
                && source[candidate_start..abs_colon].eq_ignore_ascii_case(prefix)
            {
                return true;
            }
        }
        search_from = abs_colon + 1;
    }
    false
}

fn declare_missing_namespaces(source: &str) -> String {
    // Find opening <tt ...> or <prefix:tt ...> tag
    let bytes = source.as_bytes();
    let mut i = 0;
    let mut root_end = None;
    while i < bytes.len() {
        if bytes[i] == b'<' {
            let mut j = i + 1;
            // Skip comments/PI/declarations
            if bytes.get(j).is_some_and(|b| *b == b'?' || *b == b'!') {
                i += 1;
                continue;
            }
            // Optional prefix:
            let start_name = j;
            while j < bytes.len() && (bytes[j].is_ascii_alphanumeric() || bytes[j] == b'_' || bytes[j] == b'.' || bytes[j] == b'-') {
                j += 1;
            }
            let tag_name = if bytes.get(j) == Some(&b':') {
                j += 1;
                let local_start = j;
                while j < bytes.len() && (bytes[j].is_ascii_alphanumeric() || bytes[j] == b'_' || bytes[j] == b'.' || bytes[j] == b'-') {
                    j += 1;
                }
                &source[local_start..j]
            } else {
                &source[start_name..j]
            };

            if tag_name.eq_ignore_ascii_case("tt")
                && bytes.get(j).is_some_and(|b| b.is_ascii_whitespace() || *b == b'>' || *b == b'/')
            {
                // Find closing '>' respecting quotes
                let mut k = j;
                let mut quote: Option<u8> = None;
                while k < bytes.len() {
                    let b = bytes[k];
                    if let Some(q) = quote {
                        if b == q {
                            quote = None;
                        }
                    } else if b == b'"' || b == b'\'' {
                        quote = Some(b);
                    } else if b == b'>' {
                        root_end = Some((i, k + 1));
                        break;
                    }
                    k += 1;
                }
                break;
            }
        }
        i += 1;
    }

    let Some((root_start, root_close_end)) = root_end else {
        return source.to_string();
    };
    let root_tag = &source[root_start..root_close_end];
    let root_lower = root_tag.to_ascii_lowercase();

    let mut declarations = String::new();
    for &(prefix, uri) in KNOWN_NAMESPACES {
        let xmlns_pattern = format!("xmlns:{prefix}=");
        if !root_lower.contains(&xmlns_pattern) && has_prefixed_name(source, prefix) {
            declarations.push_str(&format!(" xmlns:{prefix}=\"{uri}\""));
        }
    }

    if declarations.is_empty() {
        return source.to_string();
    }

    let insertion_offset = if root_tag.ends_with("/>") {
        root_close_end - 2
    } else {
        root_close_end - 1
    };

    let mut out = String::with_capacity(source.len() + declarations.len());
    out.push_str(&source[..insertion_offset]);
    out.push_str(&declarations);
    out.push_str(&source[insertion_offset..]);
    out
}

fn attr<'a>(node: Node<'a, 'a>, local_name: &str) -> Option<&'a str> {
    node.attributes().find_map(|a| {
        if a.name().eq_ignore_ascii_case(local_name) {
            let trimmed = a.value().trim();
            if trimmed.is_empty() {
                None
            } else {
                Some(trimmed)
            }
        } else {
            None
        }
    })
}

fn inherited_attr<'a>(node: Node<'a, 'a>, local_name: &str) -> Option<&'a str> {
    let mut curr = Some(node);
    while let Some(n) = curr {
        if n.is_element() {
            if let Some(v) = attr(n, local_name) {
                return Some(v);
            }
        }
        curr = n.parent();
    }
    None
}

fn has_local_name(node: Node<'_, '_>, expected: &str) -> bool {
    node.is_element() && node.tag_name().name().eq_ignore_ascii_case(expected)
}

fn has_supplementary_role(node: Node<'_, '_>) -> bool {
    attr(node, "role").is_some_and(|r| {
        let lower = r.to_ascii_lowercase();
        SUPPLEMENTARY_ROLES.contains(&lower.as_str())
    })
}

fn direct_text(node: Node<'_, '_>) -> String {
    let mut out = String::new();
    for child in node.children() {
        if child.is_text() {
            if let Some(t) = child.text() {
                out.push_str(t);
            }
        }
    }
    out
}

fn full_text_content(node: Node<'_, '_>) -> String {
    let mut out = String::new();
    for desc in node.descendants() {
        if desc.is_text() {
            if let Some(t) = desc.text() {
                out.push_str(t);
            }
        }
    }
    out
}

fn normalized_text(value: &str) -> String {
    value.split_whitespace().collect::<Vec<_>>().join(" ")
}

fn normalized_edge_whitespace(value: &str) -> String {
    value
        .trim_matches(|c: char| c.is_whitespace() || c == '\u{00A0}')
        .to_string()
}

fn to_milliseconds_or_null(seconds: f64) -> Option<i64> {
    let ms = seconds * 1000.0;
    if !ms.is_finite() || ms < 0.0 || ms > i64::MAX as f64 {
        return None;
    }
    Some(ms.round() as i64)
}

fn parse_time(raw_value: &str, context: TimingContext) -> Option<i64> {
    let value = raw_value.trim();
    if value.is_empty() {
        return None;
    }

    // Check offset time: e.g., 12.5s, 100ms, 2m, 1h, 30f, 50t
    let lower = value.to_ascii_lowercase();
    for &(suffix, divisor, mult) in &[
        ("ms", 1000.0, 1.0),
        ("h", 1.0, 3600.0),
        ("m", 1.0, 60.0),
        ("s", 1.0, 1.0),
        ("f", context.frame_rate, 1.0),
        ("t", context.tick_rate, 1.0),
    ] {
        if let Some(num_part) = lower.strip_suffix(suffix) {
            if !num_part.is_empty()
                && num_part
                    .bytes()
                    .all(|b| b.is_ascii_digit() || b == b'.')
            {
                let amount = num_part.parse::<f64>().ok()?;
                if amount.is_finite() && amount >= 0.0 {
                    return to_milliseconds_or_null(amount * mult / divisor);
                }
            }
            return None;
        }
    }

    let replaced = value.replace(';', ":");
    let parts: Vec<&str> = replaced.split(':').collect();
    if !(1..=4).contains(&parts.len()) {
        return None;
    }
    let mut numeric = Vec::with_capacity(parts.len());
    for part in &parts {
        let n = part.parse::<f64>().ok()?;
        if !n.is_finite() || n < 0.0 {
            return None;
        }
        numeric.push(n);
    }

    if numeric.len() >= 2 {
        let end_idx = if numeric.len() == 4 {
            numeric.len() - 1
        } else {
            numeric.len()
        };
        if numeric[1..end_idx].iter().any(|&v| v >= 60.0) {
            return None;
        }
    }

    let seconds = match numeric.len() {
        1 => numeric[0],
        2 => numeric[0] * 60.0 + numeric[1],
        3 => numeric[0] * 3600.0 + numeric[1] * 60.0 + numeric[2],
        4 => numeric[0] * 3600.0 + numeric[1] * 60.0 + numeric[2] + numeric[3] / context.frame_rate,
        _ => return None,
    };
    to_milliseconds_or_null(seconds)
}

fn read_timing_context(root: Node<'_, '_>) -> TimingContext {
    let base_frame_rate = attr(root, "frameRate")
        .and_then(|v| v.parse::<f64>().ok())
        .filter(|&v| v.is_finite() && v > 0.0)
        .unwrap_or(30.0);

    let multiplier = attr(root, "frameRateMultiplier")
        .and_then(|v| {
            let nums: Vec<f64> = v
                .split_whitespace()
                .filter_map(|p| p.parse::<f64>().ok())
                .collect();
            if nums.len() == 2 && nums[0] > 0.0 && nums[1] > 0.0 {
                Some(nums[0] / nums[1])
            } else {
                None
            }
        })
        .unwrap_or(1.0);

    let frame_rate = (base_frame_rate * multiplier).max(1.0);
    let tick_rate = attr(root, "tickRate")
        .and_then(|v| v.parse::<f64>().ok())
        .filter(|&v| v.is_finite() && v > 0.0)
        .unwrap_or(frame_rate);

    TimingContext {
        tick_rate,
        frame_rate,
    }
}

fn agent_display_name(element: Node<'_, '_>) -> Option<String> {
    let mut names: Vec<(Option<String>, String)> = Vec::new();
    for desc in element.descendants() {
        if has_local_name(desc, "name") {
            let text = normalized_text(&full_text_content(desc));
            if !text.is_empty() {
                let name_type = attr(desc, "type").map(|s| s.to_ascii_lowercase());
                names.push((name_type, text));
            }
        }
    }
    for &priority in AGENT_NAME_TYPE_PRIORITY {
        if let Some((_, val)) = names.iter().find(|(t, _)| t.as_deref() == Some(priority)) {
            return Some(val.clone());
        }
    }
    names.into_iter().next().map(|(_, val)| val)
}

fn parse_agents(root: Node<'_, '_>) -> Vec<TtmlAgent> {
    let mut declarations = Vec::new();
    let mut seen_ids = HashSet::new();

    for desc in root.descendants() {
        if !has_local_name(desc, "agent") {
            continue;
        }
        let Some(raw_id) = attr(desc, "id") else {
            continue;
        };
        let id = raw_id.trim_start_matches('#');
        if id.is_empty() || !seen_ids.insert(id.to_string()) {
            continue;
        }
        let actor_agent_id = desc
            .descendants()
            .find(|n| has_local_name(*n, "actor"))
            .and_then(|n| attr(n, "agent"))
            .map(|s| s.trim_start_matches('#'))
            .filter(|s| !s.is_empty())
            .map(ToString::to_string);

        let agent_type = match attr(desc, "type").map(|s| s.to_ascii_lowercase()).as_deref() {
            Some("person") => TtmlAgentType::Person,
            Some("character") => TtmlAgentType::Character,
            Some("group") => TtmlAgentType::Group,
            Some("organization") => TtmlAgentType::Organization,
            _ => TtmlAgentType::Other,
        };

        declarations.push(AgentDeclaration {
            id: id.to_string(),
            name: agent_display_name(desc),
            actor_agent_id,
            agent_type,
        });
    }

    let declared_names: HashMap<String, Option<String>> = declarations
        .iter()
        .map(|d| (d.id.clone(), d.name.clone()))
        .collect();

    declarations
        .into_iter()
        .enumerate()
        .map(|(idx, d)| {
            let name = d
                .name
                .or_else(|| d.actor_agent_id.and_then(|aid| declared_names.get(&aid)?.clone()));
            TtmlAgent {
                id: d.id,
                name,
                agent_type: d.agent_type,
                order: idx as i32,
            }
        })
        .collect()
}

fn parse_generic_nodes(
    element: Node<'_, '_>,
    builder: &mut TrackBuilder,
    timing_context: TimingContext,
    include_element_timing: bool,
) {
    let span_children: Vec<Node<'_, '_>> = element
        .children()
        .filter(|n| has_local_name(*n, "span"))
        .collect();
    let begin_ms = attr(element, "begin").and_then(|v| parse_time(v, timing_context));
    let end_ms = attr(element, "end").and_then(|v| parse_time(v, timing_context));
    let duration_ms = attr(element, "dur").and_then(|v| parse_time(v, timing_context));

    if include_element_timing && span_children.is_empty() && begin_ms.is_some() {
        let text = full_text_content(element);
        if !text.is_empty() {
            builder.append_segment(RawSegment {
                text,
                begin_ms,
                end_ms,
                duration_ms,
            });
        }
        return;
    }

    for child in element.children() {
        if child.is_text() {
            if let Some(t) = child.text() {
                builder.append_inter_span_text(t);
            }
        } else if has_local_name(child, "span") {
            parse_generic_nodes(child, builder, timing_context, true);
        }
    }
}

fn parse_generic_track(
    element: Node<'_, '_>,
    inherited_language: Option<&str>,
    timing_context: TimingContext,
) -> RawTrack {
    let language = attr(element, "lang").or(inherited_language).map(ToString::to_string);
    let mut builder = TrackBuilder::new(language);
    parse_generic_nodes(element, &mut builder, timing_context, true);
    builder.build(
        attr(element, "begin").and_then(|v| parse_time(v, timing_context)),
        attr(element, "end").and_then(|v| parse_time(v, timing_context)),
        attr(element, "dur").and_then(|v| parse_time(v, timing_context)),
    )
}

fn parse_head_tracks(
    root: Node<'_, '_>,
    container_name: &str,
    timing_context: TimingContext,
) -> HashMap<String, Vec<RawTrack>> {
    let mut result: HashMap<String, Vec<RawTrack>> = HashMap::new();
    for container in root.descendants() {
        if !has_local_name(container, container_name) {
            continue;
        }
        let language = attr(container, "lang");
        for text_elem in container.descendants() {
            if !has_local_name(text_elem, "text") {
                continue;
            }
            let Some(line_key) = attr(text_elem, "for").map(|s| s.trim_start_matches('#')) else {
                continue;
            };
            let track = parse_generic_track(text_elem, language, timing_context);
            if !track.text.trim().is_empty() {
                result.entry(line_key.to_string()).or_default().push(track);
            }
        }
    }
    result
}

fn parse_main_span(
    element: Node<'_, '_>,
    main: &mut TrackBuilder,
    backgrounds: &mut Vec<RawTrack>,
    translations: &mut Vec<RawTrack>,
    romanizations: &mut Vec<RawTrack>,
    timing_context: TimingContext,
) {
    let direct_span_children: Vec<Node<'_, '_>> = element
        .children()
        .filter(|n| has_local_name(*n, "span"))
        .collect();

    for &child in &direct_span_children {
        match attr(child, "role").map(|s| s.to_ascii_lowercase()).as_deref() {
            Some("x-bg") => {
                backgrounds.push(parse_generic_track(child, main.language.as_deref(), timing_context));
            }
            Some("x-translation") => {
                translations.push(parse_generic_track(child, main.language.as_deref(), timing_context));
            }
            Some("x-roman") => {
                romanizations.push(parse_generic_track(child, main.language.as_deref(), timing_context));
            }
            _ => {}
        }
    }

    let main_span_count = direct_span_children
        .iter()
        .filter(|n| !has_supplementary_role(**n))
        .count();

    let begin_ms = attr(element, "begin").and_then(|v| parse_time(v, timing_context));
    let end_ms = attr(element, "end").and_then(|v| parse_time(v, timing_context));
    let duration_ms = attr(element, "dur").and_then(|v| parse_time(v, timing_context));

    if main_span_count == 0 {
        let text = if direct_span_children.is_empty() {
            full_text_content(element)
        } else {
            direct_text(element)
        };
        if !text.is_empty() {
            main.append_segment(RawSegment {
                text,
                begin_ms,
                end_ms,
                duration_ms,
            });
        }
        return;
    }

    for child in element.children() {
        if child.is_text() {
            if let Some(t) = child.text() {
                main.append_inter_span_text(t);
            }
        } else if has_local_name(child, "span") && !has_supplementary_role(child) {
            parse_main_span(child, main, backgrounds, translations, romanizations, timing_context);
        }
    }
}

fn parse_paragraph_content(
    paragraph: Node<'_, '_>,
    timing_context: TimingContext,
) -> ParagraphContent {
    let paragraph_language = inherited_attr(paragraph, "lang").map(ToString::to_string);
    let mut main = TrackBuilder::new(paragraph_language.clone());
    let mut backgrounds = Vec::new();
    let mut translations = Vec::new();
    let mut romanizations = Vec::new();

    for child in paragraph.children() {
        if child.is_text() {
            if let Some(t) = child.text() {
                main.append_inter_span_text(t);
            }
        } else if has_local_name(child, "span") {
            match attr(child, "role").map(|s| s.to_ascii_lowercase()).as_deref() {
                Some("x-bg") => {
                    backgrounds.push(parse_generic_track(child, paragraph_language.as_deref(), timing_context));
                }
                Some("x-translation") => {
                    translations.push(parse_generic_track(child, paragraph_language.as_deref(), timing_context));
                }
                Some("x-roman") => {
                    romanizations.push(parse_generic_track(child, paragraph_language.as_deref(), timing_context));
                }
                _ => {
                    parse_main_span(
                        child,
                        &mut main,
                        &mut backgrounds,
                        &mut translations,
                        &mut romanizations,
                        timing_context,
                    );
                }
            }
        }
    }

    ParagraphContent {
        main: main.build(None, None, None),
        backgrounds: backgrounds
            .into_iter()
            .filter(|t| !t.text.trim().is_empty())
            .collect(),
        translations: translations
            .into_iter()
            .filter(|t| !t.text.trim().is_empty())
            .collect(),
        romanizations: romanizations
            .into_iter()
            .filter(|t| !t.text.trim().is_empty())
            .collect(),
    }
}

fn parse_raw_lines(
    root: Node<'_, '_>,
    timing_context: TimingContext,
    head_translations: &HashMap<String, Vec<RawTrack>>,
    head_romanizations: &HashMap<String, Vec<RawTrack>>,
) -> Vec<RawLine> {
    let mut lines = Vec::new();
    for (index, paragraph) in root
        .descendants()
        .filter(|n| has_local_name(*n, "p"))
        .enumerate()
    {
        let mut content = parse_paragraph_content(paragraph, timing_context);
        let key = attr(paragraph, "key")
            .or_else(|| attr(paragraph, "id"))
            .map(|s| s.trim_start_matches('#').to_string());
        let main_text = normalized_edge_whitespace(&content.main.text);

        let visible_is_blank = main_text.trim().is_empty()
            && content
                .backgrounds
                .iter()
                .all(|b| b.text.trim().is_empty());
        if visible_is_blank {
            continue;
        }

        let mut agent_ids = Vec::new();
        let mut seen_agents = HashSet::new();
        if let Some(raw_agents) = inherited_attr(paragraph, "agent") {
            for part in raw_agents.split_whitespace() {
                let id = part.trim_start_matches('#');
                if !id.is_empty() && seen_agents.insert(id.to_string()) {
                    agent_ids.push(id.to_string());
                }
            }
        }

        content.main.text = main_text;
        let mut translations = content.translations;
        let mut romanizations = content.romanizations;
        if let Some(ref k) = key {
            if let Some(ht) = head_translations.get(k) {
                translations.extend(ht.iter().cloned());
            }
            if let Some(hr) = head_romanizations.get(k) {
                romanizations.extend(hr.iter().cloned());
            }
        }

        lines.push(RawLine {
            key,
            source_order: index as i32,
            begin_ms: attr(paragraph, "begin").and_then(|v| parse_time(v, timing_context)),
            end_ms: attr(paragraph, "end").and_then(|v| parse_time(v, timing_context)),
            duration_ms: attr(paragraph, "dur").and_then(|v| parse_time(v, timing_context)),
            agent_ids,
            main: content.main,
            backgrounds: content.backgrounds,
            translations,
            romanizations,
        });
    }
    lines
}

fn resolve_unknown_agents(declared: Vec<TtmlAgent>, raw_lines: &[RawLine]) -> Vec<TtmlAgent> {
    let mut agents = declared;
    let mut known_ids: HashSet<String> = agents.iter().map(|a| a.id.clone()).collect();
    for line in raw_lines {
        for id in &line.agent_ids {
            if known_ids.insert(id.clone()) {
                agents.push(TtmlAgent {
                    id: id.clone(),
                    name: None,
                    agent_type: TtmlAgentType::Person,
                    order: agents.len() as i32,
                });
            }
        }
    }
    agents
}

fn minimum_raw_begin(line: &RawLine) -> Option<i64> {
    std::iter::once(&line.main)
        .chain(line.backgrounds.iter())
        .chain(line.translations.iter())
        .chain(line.romanizations.iter())
        .flat_map(|t| {
            std::iter::once(t.begin_ms).chain(t.segments.iter().map(|s| s.begin_ms))
        })
        .flatten()
        .min()
}

fn maximum_raw_end(line: &RawLine, line_start: i64) -> Option<i64> {
    let raw_max = std::iter::once(&line.main)
        .chain(line.backgrounds.iter())
        .chain(line.translations.iter())
        .chain(line.romanizations.iter())
        .flat_map(|t| {
            let track_end = t
                .end_ms
                .or_else(|| t.begin_ms.and_then(|b| t.duration_ms.map(|d| b + d)));
            std::iter::once(track_end).chain(t.segments.iter().map(|s| {
                s.end_ms
                    .or_else(|| s.begin_ms.and_then(|b| s.duration_ms.map(|d| b + d)))
            }))
        })
        .flatten()
        .max()?;
    if raw_max < line_start {
        Some(line_start + raw_max)
    } else {
        Some(raw_max)
    }
}

fn determine_track_offset(track: &RawTrack, line_range: TtmlTimeRange) -> i64 {
    let segment_ranges: Vec<(i64, i64)> = track
        .segments
        .iter()
        .filter_map(|s| {
            let start = s.begin_ms?;
            let end = s
                .end_ms
                .or_else(|| s.duration_ms.map(|d| start + d))
                .unwrap_or(start);
            Some((start, end))
        })
        .collect();

    let raw_ranges = if !segment_ranges.is_empty() {
        segment_ranges
    } else if let Some(start) = track.begin_ms {
        let end = track
            .end_ms
            .or_else(|| track.duration_ms.map(|d| start + d))
            .unwrap_or(start);
        vec![(start, end)]
    } else {
        return 0;
    };

    if raw_ranges.is_empty() || line_range.start_ms == 0 {
        return 0;
    }

    let absolute_fits = raw_ranges
        .iter()
        .all(|&(s, e)| s >= line_range.start_ms && e <= line_range.end_ms);
    if absolute_fits {
        return 0;
    }

    let relative_fits = raw_ranges.iter().all(|&(s, e)| {
        s >= 0 && line_range.start_ms + s >= line_range.start_ms && line_range.start_ms + e <= line_range.end_ms
    });
    if relative_fits {
        line_range.start_ms
    } else {
        0
    }
}

fn resolve_track(raw_track: &RawTrack, line_range: TtmlTimeRange) -> TtmlTrack {
    let offset = determine_track_offset(raw_track, line_range);
    let track_start = raw_track
        .begin_ms
        .map(|b| b + offset)
        .unwrap_or(line_range.start_ms);
    let track_end = raw_track
        .end_ms
        .map(|e| e + offset)
        .or_else(|| raw_track.duration_ms.map(|d| track_start + d))
        .unwrap_or(line_range.end_ms);

    let starts: Vec<Option<i64>> = raw_track
        .segments
        .iter()
        .map(|s| s.begin_ms.map(|b| b + offset))
        .collect();

    let resolved: Vec<TtmlSegment> = raw_track
        .segments
        .iter()
        .enumerate()
        .map(|(idx, seg)| {
            let start = starts[idx];
            let explicit_end = seg
                .end_ms
                .map(|e| e + offset)
                .or_else(|| seg.duration_ms.and_then(|d| start.map(|s| s + d)));
            let next_start = starts[idx + 1..].iter().flatten().copied().next();
            let end = explicit_end.or(next_start).unwrap_or(track_end);
            let timing = match start {
                Some(s) if end > s && s >= 0 => Some(TtmlTimeRange {
                    start_ms: s,
                    end_ms: end,
                }),
                _ => None,
            };
            TtmlSegment {
                text: seg.text.clone(),
                timing,
            }
        })
        .collect();

    let normalized_segments = if !resolved.is_empty()
        && resolved.iter().all(|s| s.timing.is_none())
        && raw_track.begin_ms.is_some()
        && (raw_track.end_ms.is_some() || raw_track.duration_ms.is_some())
        && track_end > track_start
    {
        vec![TtmlSegment {
            text: raw_track.text.clone(),
            timing: Some(TtmlTimeRange {
                start_ms: track_start,
                end_ms: track_end,
            }),
        }]
    } else {
        resolved
    };

    TtmlTrack {
        text: normalized_edge_whitespace(&raw_track.text),
        language: raw_track.language.clone(),
        segments: normalized_segments,
    }
}

fn resolve_lines(
    raw_lines: &[RawLine],
    body_end_ms: Option<i64>,
    agent_by_id: &HashMap<String, TtmlAgent>,
) -> Vec<TtmlLine> {
    let preliminary_starts: Vec<Option<i64>> = raw_lines
        .iter()
        .map(|l| l.begin_ms.or_else(|| minimum_raw_begin(l)))
        .collect();

    let mut result = Vec::new();
    for (idx, raw_line) in raw_lines.iter().enumerate() {
        let Some(line_start) = preliminary_starts[idx] else {
            continue;
        };
        let next_line_start = preliminary_starts[idx + 1..]
            .iter()
            .flatten()
            .copied()
            .find(|&s| s > line_start);
        let declared_end = raw_line
            .end_ms
            .or_else(|| raw_line.duration_ms.map(|d| line_start + d));
        let preliminary_end = declared_end
            .or_else(|| maximum_raw_end(raw_line, line_start))
            .or(next_line_start)
            .or_else(|| body_end_ms.filter(|&e| e > line_start))
            .unwrap_or_else(|| line_start.saturating_add(DEFAULT_FINAL_LINE_DURATION_MS));

        if preliminary_end <= line_start {
            continue;
        }

        let preliminary_range = TtmlTimeRange {
            start_ms: line_start,
            end_ms: preliminary_end,
        };
        let mut main = resolve_track(&raw_line.main, preliminary_range);
        let backgrounds: Vec<TtmlTrack> = raw_line
            .backgrounds
            .iter()
            .map(|t| resolve_track(t, preliminary_range))
            .collect();
        let translations: Vec<TtmlTrack> = raw_line
            .translations
            .iter()
            .map(|t| resolve_track(t, preliminary_range))
            .collect();
        let romanizations: Vec<TtmlTrack> = raw_line
            .romanizations
            .iter()
            .map(|t| resolve_track(t, preliminary_range))
            .collect();

        let mut min_start = line_start;
        let mut max_end = preliminary_end;
        for track in std::iter::once(&main)
            .chain(backgrounds.iter())
            .chain(translations.iter())
            .chain(romanizations.iter())
        {
            for seg in &track.segments {
                if let Some(t) = seg.timing {
                    min_start = min_start.min(t.start_ms);
                    max_end = max_end.max(t.end_ms);
                }
            }
        }
        if max_end <= min_start {
            continue;
        }

        let main_trimmed = normalized_edge_whitespace(&main.text);
        let visible_text = if !main_trimmed.trim().is_empty() {
            main_trimmed.clone()
        } else {
            backgrounds
                .iter()
                .map(|b| normalized_text(&b.text))
                .collect::<Vec<_>>()
                .join(" ")
        };
        main.text = main_trimmed;

        result.push(TtmlLine {
            key: raw_line.key.clone(),
            source_order: raw_line.source_order,
            timing: TtmlTimeRange {
                start_ms: min_start,
                end_ms: max_end,
            },
            text: visible_text,
            main,
            backgrounds: backgrounds
                .into_iter()
                .filter(|t| !t.text.trim().is_empty())
                .collect(),
            translations: translations
                .into_iter()
                .filter(|t| !t.text.trim().is_empty())
                .collect(),
            romanizations: romanizations
                .into_iter()
                .filter(|t| !t.text.trim().is_empty())
                .collect(),
            agents: raw_line
                .agent_ids
                .iter()
                .filter_map(|id| agent_by_id.get(id).cloned())
                .collect(),
        });
    }
    result
}

pub fn parse_ttml_document(ttml: &str) -> Result<TtmlDocument, TtmlParseError> {
    let source = ttml.trim_start_matches('\u{FEFF}').trim_start();
    if contains_unsafe_xml(source) {
        return Err(TtmlParseError::UnsafeXml);
    }

    let prepared = declare_missing_namespaces(source);
    let doc = Document::parse(&prepared).map_err(|_| TtmlParseError::MalformedXml)?;
    let root = doc.root_element();
    if !has_local_name(root, "tt") {
        return Err(TtmlParseError::MalformedXml);
    }

    let timing_context = read_timing_context(root);
    let body = root.descendants().find(|n| has_local_name(*n, "body"));
    let body_start_ms = body
        .and_then(|b| attr(b, "begin"))
        .and_then(|v| parse_time(v, timing_context))
        .unwrap_or(0);
    let body_end_ms = body
        .and_then(|b| attr(b, "end"))
        .and_then(|v| parse_time(v, timing_context))
        .or_else(|| {
            body.and_then(|b| attr(b, "dur"))
                .and_then(|v| parse_time(v, timing_context))
                .map(|d| body_start_ms + d)
        });

    let declared_agents = parse_agents(root);
    let head_romanizations = parse_head_tracks(root, "transliteration", timing_context);
    let head_translations = parse_head_tracks(root, "translation", timing_context);
    let raw_lines = parse_raw_lines(root, timing_context, &head_translations, &head_romanizations);
    if raw_lines.is_empty() {
        return Err(TtmlParseError::MissingLines);
    }

    let agents = resolve_unknown_agents(declared_agents, &raw_lines);
    let agent_by_id: HashMap<String, TtmlAgent> =
        agents.iter().map(|a| (a.id.clone(), a.clone())).collect();
    let mut lines = resolve_lines(&raw_lines, body_end_ms, &agent_by_id);
    if lines.is_empty() {
        return Err(TtmlParseError::InvalidTiming);
    }

    let has_timed_segments = lines.iter().any(|l| {
        l.main.segments.iter().any(|s| s.timing.is_some())
            || l.backgrounds
                .iter()
                .any(|t| t.segments.iter().any(|s| s.timing.is_some()))
    });

    lines.sort_by_key(|l| (l.timing.start_ms, l.source_order));

    Ok(TtmlDocument {
        language: attr(root, "lang").map(ToString::to_string),
        timing_mode: if has_timed_segments {
            TtmlTimingMode::Word
        } else {
            TtmlTimingMode::Line
        },
        agents,
        lines,
    })
}

pub fn parse_ttml_lines(ttml: &str) -> Vec<TtmlParsedLine> {
    let Ok(doc) = parse_ttml_document(ttml) else {
        return Vec::new();
    };

    doc.lines
        .into_iter()
        .map(|line| {
            let mut words: Vec<TtmlParsedWord> = line
                .main
                .segments
                .into_iter()
                .filter_map(|seg| {
                    seg.timing.map(|t| TtmlParsedWord {
                        text: seg.text,
                        start_time: t.start_ms as f64 / MILLIS_PER_SECOND,
                        end_time: t.end_ms as f64 / MILLIS_PER_SECOND,
                        is_background: false,
                    })
                })
                .collect();

            for bg in line.backgrounds {
                for seg in bg.segments {
                    if let Some(t) = seg.timing {
                        words.push(TtmlParsedWord {
                            text: seg.text,
                            start_time: t.start_ms as f64 / MILLIS_PER_SECOND,
                            end_time: t.end_ms as f64 / MILLIS_PER_SECOND,
                            is_background: true,
                        });
                    }
                }
            }

            let romanization = line
                .romanizations
                .iter()
                .find(|t| {
                    t.language
                        .as_deref()
                        .is_some_and(|l| l.to_ascii_lowercase().contains("latn"))
                })
                .or_else(|| line.romanizations.first());

            let provider_romanized_text = romanization.map(|r| normalized_text(&r.text));
            let provider_romanized_words = romanization.and_then(|r| {
                let w: Vec<String> = r
                    .segments
                    .iter()
                    .map(|s| normalized_text(&s.text))
                    .filter(|s| !s.is_empty())
                    .collect();
                if w.is_empty() {
                    None
                } else {
                    Some(w)
                }
            });
            let provider_romanized_language = romanization.and_then(|r| r.language.clone());
            let provider_translation_text = line
                .translations
                .first()
                .map(|t| normalized_text(&t.text));

            TtmlParsedLine {
                text: line.text,
                start_time: line.timing.start_ms as f64 / MILLIS_PER_SECOND,
                end_time: line.timing.end_ms as f64 / MILLIS_PER_SECOND,
                words,
                is_background: false,
                agent: line.agents.first().map(|a| a.id.clone()),
                provider_romanized_text,
                provider_romanized_words,
                provider_romanized_language,
                provider_translation_text,
            }
        })
        .collect()
}
