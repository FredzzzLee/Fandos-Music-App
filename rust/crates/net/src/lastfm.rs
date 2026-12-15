/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

use std::collections::BTreeMap;

use md5::{Digest, Md5};
use reqwest::blocking::Client;
use serde::Deserialize;
use url::Url;

use crate::NetError;

const LASTFM_USER_AGENT: &str = "ArchiveTune (https://github.com/rukamori/ArchiveTune)";

#[derive(Debug, Clone, Copy, PartialEq, Eq, uniffi::Enum)]
pub enum LastFmMobileAuthMode {
    Password,
    LegacyAuthToken,
}

#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record, Deserialize)]
pub struct LastFmSession {
    pub name: String,
    pub key: String,
    pub subscriber: i32,
}

#[derive(Debug, Deserialize)]
struct AuthResponse {
    session: LastFmSession,
}

#[derive(Debug, Deserialize)]
struct TokenResponse {
    token: String,
}

#[derive(Debug, Deserialize)]
struct LastFmApiError {
    error: i32,
    message: String,
}

pub fn md5_hex(input: &str) -> String {
    let mut hasher = Md5::new();
    hasher.update(input.as_bytes());
    let digest = hasher.finalize();
    let mut hex = String::with_capacity(32);
    for byte in digest {
        hex.push_str(&format!("{byte:02x}"));
    }
    hex
}

pub fn api_sig(params: &BTreeMap<String, String>, secret: &str) -> String {
    let mut to_hash = String::new();
    for (k, v) in params {
        to_hash.push_str(k);
        to_hash.push_str(v);
    }
    to_hash.push_str(secret);
    md5_hex(&to_hash)
}

pub fn normalize_endpoint(endpoint: &str) -> Result<String, NetError> {
    let mut parsed = Url::parse(endpoint.trim()).map_err(|e| NetError::InvalidInput {
        msg: e.to_string(),
    })?;
    let scheme = parsed.scheme().to_ascii_lowercase();
    if scheme != "http" && scheme != "https" {
        return Err(NetError::InvalidInput {
            msg: "Endpoint scheme must be http or https".to_string(),
        });
    }
    if parsed.host_str().is_none_or(str::is_empty) {
        return Err(NetError::InvalidInput {
            msg: "Endpoint host is missing".to_string(),
        });
    }
    if parsed.query().is_some() || parsed.fragment().is_some() {
        return Err(NetError::InvalidInput {
            msg: "Endpoint must not contain query or fragment".to_string(),
        });
    }

    let raw_path = parsed.path().trim();
    let normalized_path = if raw_path.is_empty() || raw_path == "/" {
        "/2.0/".to_string()
    } else {
        format!("{}/", raw_path.trim_end_matches('/'))
    };
    parsed.set_path(&normalized_path);
    Ok(parsed.to_string())
}

fn post_and_read(
    client: &Client,
    endpoint: &str,
    method: &str,
    api_key: &str,
    secret: &str,
    session_key: Option<&str>,
    extra: BTreeMap<String, String>,
) -> Result<String, NetError> {
    let mut params = BTreeMap::new();
    params.insert("method".to_string(), method.to_string());
    params.insert("api_key".to_string(), api_key.to_string());
    if let Some(sk) = session_key {
        params.insert("sk".to_string(), sk.to_string());
    }
    for (k, v) in extra {
        params.insert(k, v);
    }

    let sig = api_sig(&params, secret);
    let mut form_params: Vec<(String, String)> = params.into_iter().collect();
    form_params.push(("api_sig".to_string(), sig));
    form_params.push(("format".to_string(), "json".to_string()));

    let resp = client
        .post(endpoint)
        .header(reqwest::header::USER_AGENT, LASTFM_USER_AGENT)
        .form(&form_params)
        .send()
        .map_err(|e| NetError::Network { msg: e.to_string() })?;

    let status = resp.status();
    let text = resp.text().map_err(|e| NetError::Network { msg: e.to_string() })?;

    if !status.is_success() {
        return Err(NetError::LastFm {
            code: status.as_u16() as i32,
            msg: status.canonical_reason().unwrap_or("HTTP error").to_string(),
        });
    }

    if text.contains("\"error\"") {
        if let Ok(api_err) = serde_json::from_str::<LastFmApiError>(&text) {
            return Err(NetError::LastFm {
                code: api_err.error,
                msg: api_err.message,
            });
        }
    }

    Ok(text)
}

pub fn get_token(
    client: &Client,
    endpoint: &str,
    api_key: &str,
    secret: &str,
) -> Result<String, NetError> {
    let text = post_and_read(
        client,
        endpoint,
        "auth.getToken",
        api_key,
        secret,
        None,
        BTreeMap::new(),
    )?;
    let parsed: TokenResponse =
        serde_json::from_str(&text).map_err(|e| NetError::Parse { msg: e.to_string() })?;
    Ok(parsed.token)
}

pub fn get_session(
    client: &Client,
    endpoint: &str,
    api_key: &str,
    secret: &str,
    token: &str,
) -> Result<LastFmSession, NetError> {
    let mut extra = BTreeMap::new();
    extra.insert("token".to_string(), token.to_string());
    let text = post_and_read(
        client,
        endpoint,
        "auth.getSession",
        api_key,
        secret,
        None,
        extra,
    )?;
    let parsed: AuthResponse =
        serde_json::from_str(&text).map_err(|e| NetError::Parse { msg: e.to_string() })?;
    Ok(parsed.session)
}

pub fn get_mobile_session(
    client: &Client,
    endpoint: &str,
    api_key: &str,
    secret: &str,
    username: &str,
    password: &str,
    auth_mode: LastFmMobileAuthMode,
) -> Result<LastFmSession, NetError> {
    let mut extra = BTreeMap::new();
    extra.insert("username".to_string(), username.to_string());
    match auth_mode {
        LastFmMobileAuthMode::Password => {
            extra.insert("password".to_string(), password.to_string());
        }
        LastFmMobileAuthMode::LegacyAuthToken => {
            let combined = format!("{}{}", username.to_lowercase(), md5_hex(password));
            extra.insert("authToken".to_string(), md5_hex(&combined));
        }
    }

    let text = post_and_read(
        client,
        endpoint,
        "auth.getMobileSession",
        api_key,
        secret,
        None,
        extra,
    )?;
    let parsed: AuthResponse =
        serde_json::from_str(&text).map_err(|e| NetError::Parse { msg: e.to_string() })?;
    Ok(parsed.session)
}

#[allow(clippy::too_many_arguments)]
pub fn update_now_playing(
    client: &Client,
    endpoint: &str,
    api_key: &str,
    secret: &str,
    session_key: &str,
    artist: &str,
    track: &str,
    album: Option<String>,
    track_number: Option<i32>,
    duration: Option<i32>,
) -> Result<String, NetError> {
    let mut extra = BTreeMap::new();
    extra.insert("artist".to_string(), artist.to_string());
    extra.insert("track".to_string(), track.to_string());
    if let Some(a) = album {
        extra.insert("album".to_string(), a);
    }
    if let Some(tn) = track_number {
        extra.insert("trackNumber".to_string(), tn.to_string());
    }
    if let Some(d) = duration {
        extra.insert("duration".to_string(), d.to_string());
    }

    post_and_read(
        client,
        endpoint,
        "track.updateNowPlaying",
        api_key,
        secret,
        Some(session_key),
        extra,
    )
}

#[allow(clippy::too_many_arguments)]
pub fn scrobble(
    client: &Client,
    endpoint: &str,
    api_key: &str,
    secret: &str,
    session_key: &str,
    artist: &str,
    track: &str,
    timestamp: i64,
    album: Option<String>,
    track_number: Option<i32>,
    duration: Option<i32>,
) -> Result<String, NetError> {
    let mut extra = BTreeMap::new();
    extra.insert("artist[0]".to_string(), artist.to_string());
    extra.insert("track[0]".to_string(), track.to_string());
    extra.insert("timestamp[0]".to_string(), timestamp.to_string());
    if let Some(a) = album {
        extra.insert("album[0]".to_string(), a);
    }
    if let Some(tn) = track_number {
        extra.insert("trackNumber[0]".to_string(), tn.to_string());
    }
    if let Some(d) = duration {
        extra.insert("duration[0]".to_string(), d.to_string());
    }

    post_and_read(
        client,
        endpoint,
        "track.scrobble",
        api_key,
        secret,
        Some(session_key),
        extra,
    )
}
