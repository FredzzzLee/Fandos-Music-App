/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

mod kugou;
mod lastfm;

use std::sync::OnceLock;
use std::time::Duration;

use reqwest::blocking::Client;

pub use kugou::KuGouKeyword;
pub use lastfm::{LastFmMobileAuthMode, LastFmSession};

uniffi::setup_scaffolding!();

static HTTP_CLIENT: OnceLock<Client> = OnceLock::new();

#[derive(Debug, thiserror::Error, uniffi::Error)]
pub enum NetError {
    #[error("Network error: {msg}")]
    Network { msg: String },
    #[error("Parse error: {msg}")]
    Parse { msg: String },
    #[error("Invalid input: {msg}")]
    InvalidInput { msg: String },
    #[error("Last.fm error {code}: {msg}")]
    LastFm { code: i32, msg: String },
    #[error("Unavailable")]
    Unavailable,
}

fn http_client() -> Result<&'static Client, NetError> {
    if let Some(client) = HTTP_CLIENT.get() {
        return Ok(client);
    }
    let client = Client::builder()
        .connect_timeout(Duration::from_secs(10))
        .timeout(Duration::from_secs(15))
        .build()
        .map_err(|e| NetError::Network { msg: e.to_string() })?;
    Ok(HTTP_CLIENT.get_or_init(|| client))
}

#[uniffi::export]
pub fn kugou_generate_keyword(title: String, artist: String) -> KuGouKeyword {
    kugou::generate_keyword(&title, &artist)
}

#[uniffi::export]
pub fn kugou_normalize_lyrics(raw: String) -> String {
    kugou::normalize_lyrics(&raw)
}

#[uniffi::export]
pub fn kugou_get_lyrics(title: String, artist: String, duration: i32) -> Result<String, NetError> {
    kugou::get_lyrics(http_client()?, &title, &artist, duration)
}

#[uniffi::export]
pub fn kugou_get_all_lyrics(
    title: String,
    artist: String,
    duration: i32,
) -> Result<Vec<String>, NetError> {
    kugou::get_all_lyrics(http_client()?, &title, &artist, duration)
}

#[uniffi::export]
pub fn lastfm_normalize_endpoint(endpoint: String) -> Result<String, NetError> {
    lastfm::normalize_endpoint(&endpoint)
}

#[uniffi::export]
pub fn lastfm_get_token(
    endpoint: String,
    api_key: String,
    secret: String,
) -> Result<String, NetError> {
    lastfm::get_token(http_client()?, &endpoint, &api_key, &secret)
}

#[uniffi::export]
pub fn lastfm_get_session(
    endpoint: String,
    api_key: String,
    secret: String,
    token: String,
) -> Result<LastFmSession, NetError> {
    lastfm::get_session(http_client()?, &endpoint, &api_key, &secret, &token)
}

#[uniffi::export]
pub fn lastfm_get_mobile_session(
    endpoint: String,
    api_key: String,
    secret: String,
    username: String,
    password: String,
    auth_mode: LastFmMobileAuthMode,
) -> Result<LastFmSession, NetError> {
    lastfm::get_mobile_session(
        http_client()?,
        &endpoint,
        &api_key,
        &secret,
        &username,
        &password,
        auth_mode,
    )
}

#[uniffi::export]
#[allow(clippy::too_many_arguments)]
pub fn lastfm_update_now_playing(
    endpoint: String,
    api_key: String,
    secret: String,
    session_key: String,
    artist: String,
    track: String,
    album: Option<String>,
    track_number: Option<i32>,
    duration: Option<i32>,
) -> Result<String, NetError> {
    lastfm::update_now_playing(
        http_client()?,
        &endpoint,
        &api_key,
        &secret,
        &session_key,
        &artist,
        &track,
        album,
        track_number,
        duration,
    )
}

#[uniffi::export]
#[allow(clippy::too_many_arguments)]
pub fn lastfm_scrobble(
    endpoint: String,
    api_key: String,
    secret: String,
    session_key: String,
    artist: String,
    track: String,
    timestamp: i64,
    album: Option<String>,
    track_number: Option<i32>,
    duration: Option<i32>,
) -> Result<String, NetError> {
    lastfm::scrobble(
        http_client()?,
        &endpoint,
        &api_key,
        &secret,
        &session_key,
        &artist,
        &track,
        timestamp,
        album,
        track_number,
        duration,
    )
}

#[cfg(test)]
mod tests {
    use std::collections::BTreeMap;

    use super::*;

    #[test]
    fn normalizes_kugou_keyword_and_lyrics() {
        let kw = kugou_generate_keyword("Hello (Live)".to_string(), "A, B & C.".to_string());
        assert_eq!(kw.title, "Hello ");
        assert_eq!(kw.artist, "A、B、C");

        let raw = "[00:00.00]作词：Alice\n[00:01.00]Hello &apos;world&apos;\n[00:02.00]Line two";
        let norm = kugou_normalize_lyrics(raw.to_string());
        assert_eq!(norm, "[00:01.00]Hello 'world'\n[00:02.00]Line two");
    }

    #[test]
    fn normalizes_lastfm_endpoint_and_sig() {
        assert_eq!(
            lastfm_normalize_endpoint("https://ws.audioscrobbler.com".to_string()).unwrap(),
            "https://ws.audioscrobbler.com/2.0/"
        );
        assert!(lastfm_normalize_endpoint("ftp://example.com".to_string()).is_err());

        let mut params = BTreeMap::new();
        params.insert("api_key".to_string(), "key123".to_string());
        params.insert("method".to_string(), "auth.getToken".to_string());
        let sig = lastfm::api_sig(&params, "sec456");
        assert_eq!(sig.len(), 32);
    }
}
