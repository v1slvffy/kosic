//! Zero-GC native audio DSP engine for Kosic.
//!
//! Each ExoPlayer deck owns one [DeckDsp] instance performing:
//! - 10-band Peaking Biquad EQ (31Hz..16kHz) + Low-Shelf Bass + High-Shelf Treble
//! - Preamp, Stereo Balance, and Soft-Clip Limiter
//! - 2nd-order Butterworth Bass Swap crossover filter (120Hz..280Hz)
//! - 2nd-order Resonant DJ Filter Sweep (Low-Pass)
//! - Real-time RMS dBFS detector for Smart Quiet-Tail Trim

use crate::biquad::{
    high_pass_coeffs, high_shelf_coeffs, low_pass_coeffs, low_shelf_coeffs, peaking_coeffs,
    BiquadCoeffs,
};

pub const BAND_FREQS_HZ: [f64; 10] = [
    31.0, 62.0, 125.0, 250.0, 500.0, 1000.0, 2000.0, 4000.0, 8000.0, 16000.0,
];
const MAX_CHANNELS: usize = 8;
const EQ_FILTER_SLOTS: usize = 12;
const PEAKING_Q: f64 = 1.41;
const BASS_SHELF_HZ: f64 = 100.0;
const TREBLE_SHELF_HZ: f64 = 8000.0;

#[derive(Clone)]
pub struct EqParams {
    pub enabled: bool,
    pub preamp_db: f32,
    pub bands_db: [f32; 10],
    pub bass_db: f32,
    pub treble_db: f32,
    pub balance: f32,
    pub limiter_enabled: bool,
}

impl Default for EqParams {
    fn default() -> Self {
        Self {
            enabled: false,
            preamp_db: 0.0,
            bands_db: [0.0; 10],
            bass_db: 0.0,
            treble_db: 0.0,
            balance: 0.0,
            limiter_enabled: true,
        }
    }
}

pub struct DeckDsp {
    sample_rate: u32,
    channels: usize,

    eq_params: EqParams,
    eq_filters: Vec<BiquadCoeffs>,
    eq_z1: [[f64; MAX_CHANNELS]; EQ_FILTER_SLOTS],
    eq_z2: [[f64; MAX_CHANNELS]; EQ_FILTER_SLOTS],
    preamp_lin: f64,
    left_gain: f64,
    right_gain: f64,

    bass_cut_amount: f64,
    bass_crossover_hz: f64,
    bass_cut_coeffs: BiquadCoeffs,
    bass_z1: [f64; MAX_CHANNELS],
    bass_z2: [f64; MAX_CHANNELS],

    filter_sweep_amount: f64,
    filter_coeffs: BiquadCoeffs,
    filter_z1: [f64; MAX_CHANNELS],
    filter_z2: [f64; MAX_CHANNELS],

    last_rms_db: f32,
}

impl DeckDsp {
    pub fn new() -> Self {
        let mut dsp = Self {
            sample_rate: 48_000,
            channels: 2,
            eq_params: EqParams::default(),
            eq_filters: Vec::with_capacity(EQ_FILTER_SLOTS),
            eq_z1: [[0.0; MAX_CHANNELS]; EQ_FILTER_SLOTS],
            eq_z2: [[0.0; MAX_CHANNELS]; EQ_FILTER_SLOTS],
            preamp_lin: 1.0,
            left_gain: 1.0,
            right_gain: 1.0,
            bass_cut_amount: 0.0,
            bass_crossover_hz: 185.0,
            bass_cut_coeffs: BiquadCoeffs::bypass(),
            bass_z1: [0.0; MAX_CHANNELS],
            bass_z2: [0.0; MAX_CHANNELS],
            filter_sweep_amount: 0.0,
            filter_coeffs: BiquadCoeffs::bypass(),
            filter_z1: [0.0; MAX_CHANNELS],
            filter_z2: [f64::default(); MAX_CHANNELS],
            last_rms_db: -96.0,
        };
        dsp.rebuild_eq_filters();
        dsp.rebuild_transition_filters();
        dsp
    }

    pub fn configure(&mut self, sample_rate: u32, channels: usize) {
        self.sample_rate = sample_rate.max(8_000);
        self.channels = channels.clamp(1, MAX_CHANNELS);
        self.flush();
        self.rebuild_eq_filters();
        self.rebuild_transition_filters();
    }

    pub fn flush(&mut self) {
        self.eq_z1 = [[0.0; MAX_CHANNELS]; EQ_FILTER_SLOTS];
        self.eq_z2 = [[0.0; MAX_CHANNELS]; EQ_FILTER_SLOTS];
        self.bass_z1 = [0.0; MAX_CHANNELS];
        self.bass_z2 = [0.0; MAX_CHANNELS];
        self.filter_z1 = [0.0; MAX_CHANNELS];
        self.filter_z2 = [0.0; MAX_CHANNELS];
        self.last_rms_db = -96.0;
    }

    pub fn update_eq(&mut self, params: EqParams) {
        self.eq_params = params;
        self.rebuild_eq_filters();
    }

    pub fn update_transition(&mut self, bass_cut: f32, bass_crossover_hz: f32, filter_sweep: f32) {
        let new_cut = (bass_cut as f64).clamp(0.0, 1.0);
        let new_xo = (bass_crossover_hz as f64).clamp(100.0, 320.0);
        let new_sweep = (filter_sweep as f64).clamp(0.0, 1.0);

        let xo_changed = (new_xo - self.bass_crossover_hz).abs() > 0.5;
        let sweep_changed = (new_sweep - self.filter_sweep_amount).abs() > 0.005;

        self.bass_cut_amount = new_cut;
        self.bass_crossover_hz = new_xo;
        self.filter_sweep_amount = new_sweep;

        if xo_changed || sweep_changed {
            self.rebuild_transition_filters();
        }
    }

    pub fn last_rms_db(&self) -> f32 {
        self.last_rms_db
    }

    /// Processes interleaved 16-bit little-endian PCM in-place and returns the chunk RMS in dBFS.
    pub fn process_pcm16_in_place(&mut self, bytes: &mut [u8]) -> f32 {
        let ch_count = self.channels;
        let frame_bytes = ch_count * 2;
        if frame_bytes == 0 || bytes.len() < frame_bytes {
            return self.last_rms_db;
        }
        let frames = bytes.len() / frame_bytes;
        let active_dsp = self.eq_params.enabled
            || self.bass_cut_amount >= 0.015
            || self.filter_sweep_amount >= 0.015;

        let mut sum_sq = 0.0f64;
        let total_samples = (frames * ch_count) as f64;

        for f in 0..frames {
            for ch in 0..ch_count {
                let off = (f * ch_count + ch) * 2;
                let raw = i16::from_le_bytes([bytes[off], bytes[off + 1]]);
                let s_in = (raw as f64) / 32768.0;
                sum_sq += s_in * s_in;

                if active_dsp {
                    let s_out = self.process_sample(s_in, ch);
                    let pcm = (s_out * 32767.0).round().clamp(-32768.0, 32767.0) as i16;
                    let le = pcm.to_le_bytes();
                    bytes[off] = le[0];
                    bytes[off + 1] = le[1];
                }
            }
        }

        self.update_rms(sum_sq, total_samples)
    }

    /// Processes interleaved 32-bit little-endian float PCM in-place and returns the chunk RMS in dBFS.
    pub fn process_pcm_float_in_place(&mut self, bytes: &mut [u8]) -> f32 {
        let ch_count = self.channels;
        let frame_bytes = ch_count * 4;
        if frame_bytes == 0 || bytes.len() < frame_bytes {
            return self.last_rms_db;
        }
        let frames = bytes.len() / frame_bytes;
        let active_dsp = self.eq_params.enabled
            || self.bass_cut_amount >= 0.015
            || self.filter_sweep_amount >= 0.015;

        let mut sum_sq = 0.0f64;
        let total_samples = (frames * ch_count) as f64;

        for f in 0..frames {
            for ch in 0..ch_count {
                let off = (f * ch_count + ch) * 4;
                let raw = f32::from_le_bytes([
                    bytes[off],
                    bytes[off + 1],
                    bytes[off + 2],
                    bytes[off + 3],
                ]);
                let s_in = if raw.is_finite() { raw as f64 } else { 0.0 };
                sum_sq += s_in * s_in;

                if active_dsp {
                    let s_out = self.process_sample(s_in, ch) as f32;
                    let le = s_out.to_le_bytes();
                    bytes[off] = le[0];
                    bytes[off + 1] = le[1];
                    bytes[off + 2] = le[2];
                    bytes[off + 3] = le[3];
                }
            }
        }

        self.update_rms(sum_sq, total_samples)
    }

    #[inline]
    fn process_sample(&mut self, mut s: f64, ch: usize) -> f64 {
        if self.eq_params.enabled {
            s *= self.preamp_lin;
            for (i, c) in self.eq_filters.iter().enumerate() {
                let y = c.b0 * s + self.eq_z1[i][ch];
                self.eq_z1[i][ch] = c.b1 * s - c.a1 * y + self.eq_z2[i][ch];
                self.eq_z2[i][ch] = c.b2 * s - c.a2 * y;
                s = y;
            }
            if self.channels == 2 {
                s *= if ch == 0 {
                    self.left_gain
                } else {
                    self.right_gain
                };
            }
        }

        if self.bass_cut_amount >= 0.015 {
            let c = self.bass_cut_coeffs;
            let hp = c.b0 * s + self.bass_z1[ch];
            self.bass_z1[ch] = c.b1 * s - c.a1 * hp + self.bass_z2[ch];
            self.bass_z2[ch] = c.b2 * s - c.a2 * hp;
            s = s * (1.0 - self.bass_cut_amount) + hp * self.bass_cut_amount;
        }

        if self.filter_sweep_amount >= 0.015 {
            let c = self.filter_coeffs;
            let lp = c.b0 * s + self.filter_z1[ch];
            self.filter_z1[ch] = c.b1 * s - c.a1 * lp + self.filter_z2[ch];
            self.filter_z2[ch] = c.b2 * s - c.a2 * lp;
            s = lp;
        }

        if !s.is_finite() {
            return 0.0;
        }
        if !self.eq_params.limiter_enabled {
            return s.clamp(-1.0, 1.0);
        }
        let abs_s = s.abs();
        if abs_s <= 0.85 {
            s
        } else {
            let sign = if s >= 0.0 { 1.0 } else { -1.0 };
            sign * (0.85 + 0.15 * ((abs_s - 0.85) / 0.15).tanh())
        }
    }

    fn update_rms(&mut self, sum_sq: f64, total_samples: f64) -> f32 {
        let rms = if total_samples > 0.0 {
            (sum_sq / total_samples).sqrt()
        } else {
            0.0
        };
        let db = if rms > 1e-6 {
            (20.0 * rms.log10()).clamp(-96.0, 0.0) as f32
        } else {
            -96.0
        };
        self.last_rms_db = db;
        db
    }

    fn rebuild_eq_filters(&mut self) {
        let sr = self.sample_rate as f64;
        self.preamp_lin =
            10.0f64.powf((self.eq_params.preamp_db.clamp(-12.0, 12.0) as f64) / 20.0);
        let bal = self.eq_params.balance.clamp(-1.0, 1.0) as f64;
        self.left_gain = if bal > 0.0 { 1.0 - bal } else { 1.0 };
        self.right_gain = if bal < 0.0 { 1.0 + bal } else { 1.0 };

        self.eq_filters.clear();
        for (i, &freq) in BAND_FREQS_HZ.iter().enumerate() {
            let gain = self.eq_params.bands_db[i].clamp(-15.0, 15.0) as f64;
            if gain.abs() > 0.05 && freq < sr * 0.45 {
                self.eq_filters
                    .push(peaking_coeffs(freq, sr, PEAKING_Q, gain));
            }
        }
        let bass = self.eq_params.bass_db.clamp(-12.0, 12.0) as f64;
        if bass.abs() > 0.05 && BASS_SHELF_HZ < sr * 0.45 {
            self.eq_filters
                .push(low_shelf_coeffs(BASS_SHELF_HZ, sr, bass));
        }
        let treble = self.eq_params.treble_db.clamp(-12.0, 12.0) as f64;
        if treble.abs() > 0.05 && TREBLE_SHELF_HZ < sr * 0.45 {
            self.eq_filters
                .push(high_shelf_coeffs(TREBLE_SHELF_HZ, sr, treble));
        }
    }

    fn rebuild_transition_filters(&mut self) {
        let sr = self.sample_rate as f64;
        let xo = self.bass_crossover_hz.clamp(100.0, sr * 0.4);
        self.bass_cut_coeffs = high_pass_coeffs(xo, sr, 0.7071);

        let lp_hz =
            (18_000.0 * (-3.75 * self.filter_sweep_amount).exp()).clamp(350.0, sr * 0.45);
        self.filter_coeffs = low_pass_coeffs(lp_hz, sr, 0.92);
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn silence_returns_low_rms() {
        let mut dsp = DeckDsp::new();
        dsp.configure(48_000, 2);
        let mut buf = vec![0u8; 4096];
        let rms = dsp.process_pcm16_in_place(&mut buf);
        assert!(rms <= -90.0);
    }

    #[test]
    fn eq_and_transition_process_without_nan() {
        let mut dsp = DeckDsp::new();
        dsp.configure(48_000, 2);
        dsp.update_eq(EqParams {
            enabled: true,
            preamp_db: 3.0,
            bands_db: [6.0, 4.0, 2.0, 0.0, -1.0, 0.0, 2.0, 3.0, 4.0, 5.0],
            bass_db: 3.0,
            treble_db: 2.0,
            balance: 0.0,
            limiter_enabled: true,
        });
        dsp.update_transition(0.8, 190.0, 0.6);

        let mut samples = Vec::with_capacity(512 * 4);
        for i in 0..512 {
            let v = ((i as f32) * 0.1).sin() * 0.6;
            samples.extend_from_slice(&v.to_le_bytes());
        }
        let rms = dsp.process_pcm_float_in_place(&mut samples);
        assert!(rms > -30.0 && rms <= 0.0);
    }
}
