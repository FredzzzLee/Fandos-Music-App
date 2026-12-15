/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

use std::sync::OnceLock;
use std::time::Duration;

use reqwest::blocking::Client;
use serde::Deserialize;

uniffi::setup_scaffolding!();

const LRCLIB_SEARCH_URL: &str = "https://lrclib.net/api/search";
const MAX_SEARCH_RESULTS: usize = 5;
const MAX_DURATION_DELTA_SECONDS: i32 = 2;

static HTTP_CLIENT: OnceLock<Client> = OnceLock::new();

fn http_client() -> Result<&'static Client, LrcLibError> {
    if let Some(client) = HTTP_CLIENT.get() {
        return Ok(client);
    }

    let client = Client::builder()
        .connect_timeout(Duration::from_secs(10))
        .timeout(Duration::from_secs(15))
        .user_agent("FandosMusic/1.0")
        .build()
        .map_err(|e| LrcLibError::Network {
            msg: e.to_string(),
        })?;

    Ok(HTTP_CLIENT.get_or_init(|| client))
}

#[derive(Debug, Clone, PartialEq, uniffi::Record, Deserialize)]
pub struct LrcTrack {
    pub id: i64,
    #[serde(rename = "trackName")]
    pub track_name: String,
    #[serde(rename = "artistName")]
    pub artist_name: String,
    pub duration: f64,
    #[serde(rename = "plainLyrics")]
    pub plain_lyrics: Option<String>,
    #[serde(rename = "syncedLyrics")]
    pub synced_lyrics: Option<String>,
}

#[derive(Debug, thiserror::Error, uniffi::Error)]
pub enum LrcLibError {
    #[error("Network error: {msg}")]
    Network { msg: String },
    #[error("Parse error: {msg}")]
    Parse { msg: String },
    #[error("Lyrics unavailable")]
    Unavailable,
}

fn is_usable_lyrics(lyrics: Option<&str>) -> bool {
    lyrics.is_some_and(|s| !s.trim().is_empty())
}

impl LrcTrack {
    fn preferred_lyrics(&self) -> Option<&str> {
        self.synced_lyrics
            .as_deref()
            .filter(|s| !s.trim().is_empty())
            .or_else(|| {
                self.plain_lyrics
                    .as_deref()
                    .filter(|s| !s.trim().is_empty())
            })
    }

    fn matches_duration(&self, duration: i32) -> bool {
        duration == -1 || (self.duration as i32 - duration).abs() <= MAX_DURATION_DELTA_SECONDS
    }
}

fn levenshtein_distance(s1: &str, s2: &str) -> usize {
    let a: Vec<char> = s1.chars().collect();
    let b: Vec<char> = s2.chars().collect();
    let len1 = a.len();
    let len2 = b.len();

    let mut prev: Vec<usize> = (0..=len2).collect();
    let mut curr = vec![0usize; len2 + 1];

    for i in 1..=len1 {
        curr[0] = i;
        for j in 1..=len2 {
            let cost = usize::from(a[i - 1] != b[j - 1]);
            curr[j] = (prev[j] + 1)
                .min(curr[j - 1] + 1)
                .min(prev[j - 1] + cost);
        }
        std::mem::swap(&mut prev, &mut curr);
    }

    prev[len2]
}

fn string_similarity(str1: &str, str2: &str, take_max_with_distance: bool) -> f64 {
    let s1 = str1.trim().to_lowercase();
    let s2 = str2.trim().to_lowercase();

    if s1 == s2 {
        return 1.0;
    }
    if s1.is_empty() || s2.is_empty() {
        return 0.0;
    }

    let contains_score = if s1.contains(&s2) || s2.contains(&s1) {
        0.8
    } else {
        0.0
    };

    if !take_max_with_distance && contains_score > 0.0 {
        return contains_score;
    }

    let max_len = s1.chars().count().max(s2.chars().count()) as f64;
    let dist = levenshtein_distance(&s1, &s2) as f64;
    let dist_score = 1.0 - (dist / max_len);

    if take_max_with_distance {
        contains_score.max(dist_score)
    } else {
        dist_score
    }
}

fn find_best_match<'a>(
    tracks: &'a [LrcTrack],
    track_name: &str,
    artist_name: &str,
) -> Option<&'a LrcTrack> {
    let best = tracks.iter().max_by(|a, b| {
        let score_track = |t: &LrcTrack| {
            let title_sim = string_similarity(track_name, &t.track_name, true);
            let artist_sim = string_similarity(artist_name, &t.artist_name, true);
            let mut score = (title_sim + artist_sim) / 2.0;
            if t.synced_lyrics.is_some() {
                score += 0.1;
            }
            score
        };
        score_track(a).total_cmp(&score_track(b))
    })?;

    let title_sim = string_similarity(track_name, &best.track_name, true);
    let artist_sim = string_similarity(artist_name, &best.artist_name, true);
    if (title_sim + artist_sim) / 2.0 > 0.6 {
        Some(best)
    } else {
        None
    }
}

fn select_best_lyrics(
    tracks: &[LrcTrack],
    title: &str,
    artist: &str,
    duration: i32,
) -> Option<String> {
    if tracks.is_empty() {
        return None;
    }

    let matched = if duration == -1 {
        find_best_match(tracks, title, artist)
    } else {
        tracks
            .iter()
            .min_by_key(|t| (t.duration as i32 - duration).abs())
            .filter(|t| (t.duration as i32 - duration).abs() <= MAX_DURATION_DELTA_SECONDS)
    };

    matched.and_then(|t| t.preferred_lyrics().map(str::to_owned))
}

fn rank_all_lyrics(
    tracks: &[LrcTrack],
    title: &str,
    artist: &str,
    duration: i32,
) -> Vec<String> {
    let mut indices: Vec<usize> = (0..tracks.len()).collect();

    if duration == -1 {
        indices.sort_by(|&ia, &ib| {
            let score_of = |t: &LrcTrack| {
                let mut score = 0.0;
                if is_usable_lyrics(t.synced_lyrics.as_deref()) {
                    score += 1.0;
                }
                if is_usable_lyrics(t.plain_lyrics.as_deref()) {
                    score += 0.25;
                }
                let title_sim = string_similarity(title, &t.track_name, false);
                let artist_sim = string_similarity(artist, &t.artist_name, false);
                score + (title_sim + artist_sim) / 2.0
            };
            score_of(&tracks[ib]).total_cmp(&score_of(&tracks[ia]))
        });
    } else {
        indices.sort_by_key(|&i| (tracks[i].duration as i32 - duration).abs());
    }

    let mut results = Vec::new();
    let mut emitted_plain = false;

    for idx in indices {
        if results.len() >= MAX_SEARCH_RESULTS {
            break;
        }
        let track = &tracks[idx];
        if !track.matches_duration(duration) {
            continue;
        }

        if let Some(synced) = track.synced_lyrics.as_deref().filter(|s| !s.trim().is_empty()) {
            results.push(synced.to_owned());
        }

        if !emitted_plain && results.len() < MAX_SEARCH_RESULTS {
            if let Some(plain) = track.plain_lyrics.as_deref().filter(|s| !s.trim().is_empty()) {
                results.push(plain.to_owned());
                emitted_plain = true;
            }
        }
    }

    results
}

#[uniffi::export]
pub fn query_lyrics(
    artist: String,
    title: String,
    album: Option<String>,
) -> Result<Vec<LrcTrack>, LrcLibError> {
    let client = http_client()?;
    let mut params = vec![("track_name", title), ("artist_name", artist)];
    if let Some(album_name) = album {
        params.push(("album_name", album_name));
    }

    let response = client
        .get(LRCLIB_SEARCH_URL)
        .query(&params)
        .send()
        .and_then(|r| r.error_for_status())
        .map_err(|e| LrcLibError::Network {
            msg: e.to_string(),
        })?;

    let tracks: Vec<LrcTrack> = response.json().map_err(|e| LrcLibError::Parse {
        msg: e.to_string(),
    })?;

    Ok(tracks
        .into_iter()
        .filter(|t| {
            is_usable_lyrics(t.synced_lyrics.as_deref())
                || is_usable_lyrics(t.plain_lyrics.as_deref())
        })
        .collect())
}

#[uniffi::export]
pub fn get_lyrics(
    title: String,
    artist: String,
    duration: i32,
    album: Option<String>,
) -> Result<String, LrcLibError> {
    let tracks = query_lyrics(artist.clone(), title.clone(), album)?;
    select_best_lyrics(&tracks, &title, &artist, duration).ok_or(LrcLibError::Unavailable)
}

#[uniffi::export]
pub fn get_all_lyrics(
    title: String,
    artist: String,
    duration: i32,
    album: Option<String>,
) -> Result<Vec<String>, LrcLibError> {
    let tracks = query_lyrics(artist.clone(), title.clone(), album)?;
    Ok(rank_all_lyrics(&tracks, &title, &artist, duration))
}

#[cfg(test)]
mod tests {
    use super::*;

    fn sample_track(
        id: i64,
        track_name: &str,
        artist_name: &str,
        duration: f64,
        plain: Option<&str>,
        synced: Option<&str>,
    ) -> LrcTrack {
        LrcTrack {
            id,
            track_name: track_name.to_owned(),
            artist_name: artist_name.to_owned(),
            duration,
            plain_lyrics: plain.map(str::to_owned),
            synced_lyrics: synced.map(str::to_owned),
        }
    }

    #[test]
    fn selects_closest_duration_within_delta() {
        let tracks = vec![
            sample_track(1, "Song", "Artist", 210.0, Some("plain1"), None),
            sample_track(2, "Song", "Artist", 201.0, None, Some("[00:01.00] synced2")),
        ];
        let res = select_best_lyrics(&tracks, "Song", "Artist", 200);
        assert_eq!(res.as_deref(), Some("[00:01.00] synced2"));
    }

    #[test]
    fn rejects_duration_outside_delta() {
        let tracks = vec![sample_track(1, "Song", "Artist", 210.0, Some("plain1"), None)];
        let res = select_best_lyrics(&tracks, "Song", "Artist", 200);
        assert_eq!(res, None);
    }

    #[test]
    fn best_match_without_duration_prefers_similar_synced() {
        let tracks = vec![
            sample_track(1, "Completely Different", "Other", 180.0, Some("p1"), None),
            sample_track(2, "Night Dancer", "imase", 210.0, None, Some("[00:05.00] hi")),
        ];
        let res = select_best_lyrics(&tracks, "Night Dancer", "imase", -1);
        assert_eq!(res.as_deref(), Some("[00:05.00] hi"));
    }

    #[test]
    fn rank_all_limits_to_five_and_one_plain() {
        let tracks = vec![
            sample_track(1, "A", "B", 100.0, Some("plain1"), Some("sync1")),
            sample_track(2, "A", "B", 100.0, Some("plain2"), Some("sync2")),
            sample_track(3, "A", "B", 100.0, None, Some("sync3")),
            sample_track(4, "A", "B", 100.0, None, Some("sync4")),
            sample_track(5, "A", "B", 100.0, None, Some("sync5")),
        ];
        let all = rank_all_lyrics(&tracks, "A", "B", 100);
        assert_eq!(all.len(), 5);
        assert_eq!(all[0], "sync1");
        assert_eq!(all[1], "plain1");
        assert_eq!(all[2], "sync2");
        assert_eq!(all[3], "sync3");
        assert_eq!(all[4], "sync4");
    }
}
