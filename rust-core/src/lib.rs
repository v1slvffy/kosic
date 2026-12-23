//! Native metadata + zero-GC audio DSP core for Kosic.
//!
//! Modules:
//! - `metadata`: Hi-res properties, cover art, and embedded lyrics (`lofty`).
//! - `biquad`: RBJ biquad filter coefficient generators.
//! - `dsp`: Per-deck zero-GC audio processor (10-band EQ, Bass Swap, Filter Sweep, RMS).
//! - `jni_bridge`: FFI-safe Android JNI bindings (`jni 0.22` `EnvUnowned`).

pub mod biquad;
pub mod dsp;
pub mod metadata;

#[cfg(target_os = "android")]
#[deny(improper_ctypes_definitions)]
pub mod jni_bridge;

pub use metadata::{parse_path, parse_path_json, read_cover, TrackMeta};
