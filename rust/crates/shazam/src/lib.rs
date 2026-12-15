/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

use std::f64::consts::PI;
use std::sync::Mutex;

use base64::engine::general_purpose::STANDARD as BASE64_STANDARD;
use base64::Engine;

uniffi::setup_scaffolding!();

const SAMPLE_RATE_HZ: i32 = 16_000;
const FFT_SIZE: usize = 2048;
const FFT_BINS: usize = 1025;
const RING_HISTORY: usize = 256;
const CHUNK_SAMPLES: usize = 128;

#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct ShazamSignature {
    pub uri: String,
    pub sample_duration_ms: i64,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
struct FrequencyPeak {
    fft_pass_number: i32,
    peak_magnitude: i32,
    corrected_peak_frequency_bin: i32,
}

struct Fft2048 {
    cos_table: Vec<f64>,
    sin_table: Vec<f64>,
    bit_reversal: Vec<usize>,
}

impl Fft2048 {
    fn new() -> Self {
        let n = FFT_SIZE;
        let half = n / 2;
        let cos_table = (0..half)
            .map(|i| (2.0 * PI * i as f64 / n as f64).cos())
            .collect();
        let sin_table = (0..half)
            .map(|i| (2.0 * PI * i as f64 / n as f64).sin())
            .collect();
        let bits = n.trailing_zeros();
        let bit_reversal = (0..n)
            .map(|i| (i.reverse_bits()) >> (usize::BITS - bits))
            .collect();

        Self {
            cos_table,
            sin_table,
            bit_reversal,
        }
    }

    fn fft(&self, real: &mut [f64; FFT_SIZE], imag: &mut [f64; FFT_SIZE]) {
        for (i, &j) in self.bit_reversal.iter().enumerate() {
            if j > i {
                real.swap(i, j);
                imag.swap(i, j);
            }
        }

        let mut len = 2;
        while len <= FFT_SIZE {
            let half_len = len / 2;
            let table_step = FFT_SIZE / len;
            let mut i = 0;
            while i < FFT_SIZE {
                let mut k = 0;
                for j in 0..half_len {
                    let cos = self.cos_table[k];
                    let sin = self.sin_table[k];
                    let i1 = i + j;
                    let i2 = i1 + half_len;

                    let r2 = real[i2];
                    let im2 = imag[i2];
                    let tpre = r2 * cos + im2 * sin;
                    let tpim = -r2 * sin + im2 * cos;

                    real[i2] = real[i1] - tpre;
                    imag[i2] = imag[i1] - tpim;
                    real[i1] += tpre;
                    imag[i1] += tpim;

                    k += table_step;
                }
                i += len;
            }
            len <<= 1;
        }
    }
}

struct ShazamState {
    max_time_seconds: f64,
    max_peaks: usize,
    pending: Vec<i32>,
    processed_samples: usize,
    fft: Fft2048,
    window: Vec<f64>,
    real_buffer: [f64; FFT_SIZE],
    imag_buffer: [f64; FFT_SIZE],
    ring_samples: [i32; FFT_SIZE],
    ring_sample_pos: usize,
    fft_outputs: Vec<[f64; FFT_BINS]>,
    fft_pos: usize,
    fft_written: usize,
    spread_outputs: Vec<[f64; FFT_BINS]>,
    spread_pos: usize,
    spread_written: usize,
    signature_number_samples: i32,
    band_to_peaks: [Vec<FrequencyPeak>; 4],
}

impl ShazamState {
    fn new(max_time_seconds: f64, max_peaks: i32) -> Self {
        let window = (0..FFT_SIZE)
            .map(|i| {
                let n = 2050;
                let j = i + 1;
                0.5 - 0.5 * (2.0 * PI * j as f64 / (n - 1) as f64).cos()
            })
            .collect();

        Self {
            max_time_seconds,
            max_peaks: max_peaks.max(0) as usize,
            pending: Vec::with_capacity(8192),
            processed_samples: 0,
            fft: Fft2048::new(),
            window,
            real_buffer: [0.0; FFT_SIZE],
            imag_buffer: [0.0; FFT_SIZE],
            ring_samples: [0; FFT_SIZE],
            ring_sample_pos: 0,
            fft_outputs: vec![[0.0; FFT_BINS]; RING_HISTORY],
            fft_pos: 0,
            fft_written: 0,
            spread_outputs: vec![[0.0; FFT_BINS]; RING_HISTORY],
            spread_pos: 0,
            spread_written: 0,
            signature_number_samples: 0,
            band_to_peaks: [Vec::new(), Vec::new(), Vec::new(), Vec::new()],
        }
    }

    fn reset(&mut self) {
        self.pending.clear();
        self.processed_samples = 0;
        self.ring_samples.fill(0);
        self.ring_sample_pos = 0;
        self.fft_pos = 0;
        self.fft_written = 0;
        self.spread_pos = 0;
        self.spread_written = 0;
        self.signature_number_samples = 0;
        for peaks in &mut self.band_to_peaks {
            peaks.clear();
        }
    }

    fn feed_pcm16_le_bytes(&mut self, pcm_bytes: &[u8]) {
        let sample_count = pcm_bytes.len() / 2;
        self.pending.reserve(sample_count);
        for chunk in pcm_bytes.chunks_exact(2) {
            let sample = i16::from_le_bytes([chunk[0], chunk[1]]);
            self.pending.push(sample as i32);
        }
    }

    fn total_peaks(&self) -> usize {
        self.band_to_peaks.iter().map(Vec::len).sum()
    }

    fn next_signature_or_null(&mut self) -> Option<ShazamSignature> {
        if self.pending.len().saturating_sub(self.processed_samples) < CHUNK_SAMPLES {
            return None;
        }

        while self.pending.len().saturating_sub(self.processed_samples) >= CHUNK_SAMPLES
            && ((self.signature_number_samples as f64 / SAMPLE_RATE_HZ as f64)
                < self.max_time_seconds
                || self.total_peaks() < self.max_peaks)
        {
            let start = self.processed_samples;
            self.process_chunk(start);
            self.processed_samples += CHUNK_SAMPLES;
        }

        if self.total_peaks() == 0 {
            return None;
        }

        let uri = self.encode_to_uri();
        let sample_duration_ms = (self.signature_number_samples as i64 * 1000) / SAMPLE_RATE_HZ as i64;
        self.reset();

        Some(ShazamSignature {
            uri,
            sample_duration_ms,
        })
    }

    fn process_chunk(&mut self, start: usize) {
        self.signature_number_samples += CHUNK_SAMPLES as i32;
        self.do_fft(start);
        self.do_peak_spreading();
        if self.spread_written >= 46 {
            self.do_peak_recognition();
        }
    }

    fn do_fft(&mut self, start: usize) {
        for &sample in &self.pending[start..start + CHUNK_SAMPLES] {
            self.ring_samples[self.ring_sample_pos] = sample;
            self.ring_sample_pos += 1;
            if self.ring_sample_pos == FFT_SIZE {
                self.ring_sample_pos = 0;
            }
        }

        let mut p = self.ring_sample_pos;
        for idx in 0..FFT_SIZE {
            if p == FFT_SIZE {
                p = 0;
            }
            self.real_buffer[idx] = self.ring_samples[p] as f64 * self.window[idx];
            self.imag_buffer[idx] = 0.0;
            p += 1;
        }

        self.fft.fft(&mut self.real_buffer, &mut self.imag_buffer);

        let out = &mut self.fft_outputs[self.fft_pos];
        for k in 0..FFT_BINS {
            let re = self.real_buffer[k];
            let im = self.imag_buffer[k];
            let v = (re * re + im * im) / 131_072.0;
            out[k] = if v <= 1e-10 { 1e-10 } else { v };
        }

        self.fft_pos = (self.fft_pos + 1) % RING_HISTORY;
        self.fft_written += 1;
    }

    fn do_peak_spreading(&mut self) {
        let last_fft_index = (self.fft_pos as isize - 1).rem_euclid(RING_HISTORY as isize) as usize;
        let origin = &self.fft_outputs[last_fft_index];

        let mut origin_spread = [0.0f64; FFT_BINS];
        for i in 0..=1021 {
            origin_spread[i] = origin[i].max(origin[i + 1].max(origin[i + 2]));
        }
        origin_spread[1022] = origin[1022];
        origin_spread[1023] = origin[1023];
        origin_spread[1024] = origin[1024];

        let i1 = (self.spread_pos as isize - 1).rem_euclid(RING_HISTORY as isize) as usize;
        let i2 = (self.spread_pos as isize - 3).rem_euclid(RING_HISTORY as isize) as usize;
        let i3 = (self.spread_pos as isize - 6).rem_euclid(RING_HISTORY as isize) as usize;

        for bin in 0..FFT_BINS {
            let m1 = origin_spread[bin].max(self.spread_outputs[i1][bin]);
            self.spread_outputs[i1][bin] = m1;
            let m2 = m1.max(self.spread_outputs[i2][bin]);
            self.spread_outputs[i2][bin] = m2;
            let m3 = m2.max(self.spread_outputs[i3][bin]);
            self.spread_outputs[i3][bin] = m3;
        }

        self.spread_outputs[self.spread_pos] = origin_spread;
        self.spread_pos = (self.spread_pos + 1) % RING_HISTORY;
        self.spread_written += 1;
    }

    fn do_peak_recognition(&mut self) {
        const FREQ_OFFSETS: [isize; 8] = [-10, -7, -4, -3, 1, 2, 5, 8];
        const TIME_OFFSETS: [isize; 14] = [
            -53, -45, 165, 172, 179, 186, 193, 200, 214, 221, 228, 235, 242, 249,
        ];

        let fft_minus_46_idx =
            (self.fft_pos as isize - 46).rem_euclid(RING_HISTORY as isize) as usize;
        let spread_minus_49_idx =
            (self.spread_pos as isize - 49).rem_euclid(RING_HISTORY as isize) as usize;

        let fft_minus_46 = &self.fft_outputs[fft_minus_46_idx];
        let spread_minus_49 = &self.spread_outputs[spread_minus_49_idx];

        for bin in 10..=1014 {
            let energy = fft_minus_46[bin];
            if energy < (1.0 / 64.0) || energy < spread_minus_49[bin - 1] {
                continue;
            }

            let mut max_neighbor = 0.0f64;
            for &offset in &FREQ_OFFSETS {
                let neighbor_bin = (bin as isize + offset) as usize;
                max_neighbor = max_neighbor.max(spread_minus_49[neighbor_bin]);
            }

            if energy <= max_neighbor {
                continue;
            }

            let mut max_time_neighbor = max_neighbor;
            for &time_offset in &TIME_OFFSETS {
                let idx = (self.spread_pos as isize + time_offset)
                    .rem_euclid(RING_HISTORY as isize) as usize;
                max_time_neighbor = max_time_neighbor.max(self.spread_outputs[idx][bin - 1]);
            }

            if energy <= max_time_neighbor {
                continue;
            }

            let fft_number = (self.spread_written - 46) as i32;
            let peak_magnitude = energy.max(1.0 / 64.0).ln() * 1477.3 + 6144.0;
            let peak_magnitude_before =
                fft_minus_46[bin - 1].max(1.0 / 64.0).ln() * 1477.3 + 6144.0;
            let peak_magnitude_after =
                fft_minus_46[bin + 1].max(1.0 / 64.0).ln() * 1477.3 + 6144.0;

            let variation1 = peak_magnitude * 2.0 - peak_magnitude_before - peak_magnitude_after;
            if variation1 <= 0.0 {
                continue;
            }

            let variation2 = (peak_magnitude_after - peak_magnitude_before) * 32.0 / variation1;
            let corrected_bin = bin as f64 * 64.0 + variation2;
            let freq_hz = corrected_bin * (SAMPLE_RATE_HZ as f64 / 2.0 / 1024.0 / 64.0);

            let band_idx = if (250.0..=520.0).contains(&freq_hz) {
                Some(0)
            } else if freq_hz > 520.0 && freq_hz <= 1450.0 {
                Some(1)
            } else if freq_hz > 1450.0 && freq_hz <= 3500.0 {
                Some(2)
            } else if freq_hz > 3500.0 && freq_hz <= 5500.0 {
                Some(3)
            } else {
                None
            };

            if let Some(band) = band_idx {
                self.band_to_peaks[band].push(FrequencyPeak {
                    fft_pass_number: fft_number,
                    peak_magnitude: peak_magnitude as i32,
                    corrected_peak_frequency_bin: corrected_bin as i32,
                });
            }
        }
    }

    fn encode_to_uri(&self) -> String {
        let binary = self.encode_to_binary();
        format!(
            "data:audio/vnd.shazam.sig;base64,{}",
            BASE64_STANDARD.encode(&binary)
        )
    }

    fn encode_to_binary(&self) -> Vec<u8> {
        let mut contents = Vec::new();

        for (band_value, peaks) in self.band_to_peaks.iter().enumerate() {
            if peaks.is_empty() {
                continue;
            }

            let mut peaks_bytes = Vec::with_capacity(peaks.len() * 5);
            let mut last_fft_pass = 0i32;

            for peak in peaks {
                let mut delta = peak.fft_pass_number - last_fft_pass;
                if delta >= 255 {
                    peaks_bytes.push(0xFF);
                    peaks_bytes.extend_from_slice(&peak.fft_pass_number.to_le_bytes());
                    delta = 0;
                }
                peaks_bytes.push(delta.clamp(0, 254) as u8);
                peaks_bytes.extend_from_slice(&(peak.peak_magnitude as i16).to_le_bytes());
                peaks_bytes
                    .extend_from_slice(&(peak.corrected_peak_frequency_bin as i16).to_le_bytes());
                last_fft_pass = peak.fft_pass_number;
            }

            let tag = 0x6003_0040u32 + band_value as u32;
            contents.extend_from_slice(&tag.to_le_bytes());
            contents.extend_from_slice(&(peaks_bytes.len() as i32).to_le_bytes());
            contents.extend_from_slice(&peaks_bytes);

            let padding = (-(peaks_bytes.len() as isize)).rem_euclid(4) as usize;
            contents.resize(contents.len() + padding, 0);
        }

        let size_minus_header = (contents.len() + 8) as i32;
        let mut full = Vec::with_capacity(48 + 8 + contents.len());

        // 48-byte little-endian header
        full.extend_from_slice(&0xCAFE_2580u32.to_le_bytes());
        full.extend_from_slice(&0i32.to_le_bytes()); // CRC placeholder
        full.extend_from_slice(&size_minus_header.to_le_bytes());
        full.extend_from_slice(&0x9411_9C00u32.to_le_bytes());
        full.extend_from_slice(&0i32.to_le_bytes());
        full.extend_from_slice(&0i32.to_le_bytes());
        full.extend_from_slice(&0i32.to_le_bytes());
        let sample_rate_id: i32 = 3;
        full.extend_from_slice(&(sample_rate_id << 27).to_le_bytes());
        full.extend_from_slice(&0i32.to_le_bytes());
        full.extend_from_slice(&0i32.to_le_bytes());
        let shifted_samples =
            (self.signature_number_samples as f64 + SAMPLE_RATE_HZ as f64 * 0.24) as i32;
        full.extend_from_slice(&shifted_samples.to_le_bytes());
        full.extend_from_slice(&((15i32 << 19) + 0x40000).to_le_bytes());

        full.extend_from_slice(&0x4000_0000i32.to_le_bytes());
        full.extend_from_slice(&size_minus_header.to_le_bytes());
        full.extend_from_slice(&contents);

        let crc = crc32fast::hash(&full[8..]);
        full[4..8].copy_from_slice(&crc.to_le_bytes());

        full
    }
}

#[derive(uniffi::Object)]
pub struct ShazamEngine {
    state: Mutex<ShazamState>,
}

#[uniffi::export]
impl ShazamEngine {
    #[uniffi::constructor]
    pub fn new(max_time_seconds: f64, max_peaks: i32) -> Self {
        Self {
            state: Mutex::new(ShazamState::new(max_time_seconds, max_peaks)),
        }
    }

    pub fn feed_pcm16_le_bytes(&self, pcm_bytes: Vec<u8>) {
        if let Ok(mut guard) = self.state.lock() {
            guard.feed_pcm16_le_bytes(&pcm_bytes);
        }
    }

    pub fn reset(&self) {
        if let Ok(mut guard) = self.state.lock() {
            guard.reset();
        }
    }

    pub fn next_signature_or_null(&self) -> Option<ShazamSignature> {
        self.state.lock().ok()?.next_signature_or_null()
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn generates_signature_for_multi_tone_pcm() {
        let engine = ShazamEngine::new(3.1, 255);
        // 3.5 seconds of 16kHz PCM with harmonics inside Shazam frequency bands (440Hz, 880Hz, 1760Hz, 3800Hz)
        let num_samples = 16_000 * 3 + 8_000;
        let mut bytes = Vec::with_capacity(num_samples * 2);
        for i in 0..num_samples {
            let t = i as f64 / 16_000.0;
            let amp = 0.25 * (2.0 * PI * 440.0 * t).sin()
                + 0.25 * (2.0 * PI * 880.0 * t).sin()
                + 0.20 * (2.0 * PI * 1760.0 * t).sin()
                + 0.15 * (2.0 * PI * 3800.0 * t).sin()
                + 0.10 * (2.0 * PI * (440.0 + t * 200.0) * t).sin();
            let sample = (amp * 16_000.0).clamp(-32768.0, 32767.0) as i16;
            bytes.extend_from_slice(&sample.to_le_bytes());
        }

        engine.feed_pcm16_le_bytes(bytes);
        let sig = engine.next_signature_or_null().expect("should produce signature");
        assert!(sig.uri.starts_with("data:audio/vnd.shazam.sig;base64,"));
        assert!(sig.sample_duration_ms >= 3000);
        // Reset should have occurred after producing signature
        assert!(engine.next_signature_or_null().is_none());
    }

    #[test]
    fn returns_none_when_insufficient_samples() {
        let engine = ShazamEngine::new(3.1, 255);
        engine.feed_pcm16_le_bytes(vec![0u8; 100]);
        assert!(engine.next_signature_or_null().is_none());
    }
}
