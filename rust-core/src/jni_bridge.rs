//! FFI-safe JNI exports (`jni 0.22` `EnvUnowned` + `with_env`) consumed by:
//! - `com.kosic.app.backend.scanner.RustMetadata` (lofty tag/hi-res/lyrics/cover parser)
//! - `com.kosic.app.backend.dsp.RustAudioBridge` (zero-GC native DSP engine)

use std::slice;
use std::sync::Mutex;

use jni::errors::LogErrorAndDefault;
use jni::objects::{JByteBuffer, JClass, JFloatArray, JString};
use jni::sys::{jbyteArray, jfloat, jint, jlong, jstring};
use jni::{Env, EnvUnowned};

use crate::dsp::{DeckDsp, EqParams};
use crate::metadata;

fn path_from_env(env: &mut Env<'_>, path: &JString<'_>) -> Option<String> {
    let chars = path.mutf8_chars(env).ok()?;
    Some(chars.to_str().into_owned())
}

// ============================================================================
// Metadata JNI (`com.kosic.app.backend.scanner.RustMetadata`)
// ============================================================================

#[no_mangle]
pub extern "system" fn Java_com_kosic_app_backend_scanner_RustMetadata_nativeParsePath<'local>(
    mut unowned_env: EnvUnowned<'local>,
    _class: JClass<'local>,
    path: JString<'local>,
) -> jstring {
    unowned_env
        .with_env(|env| -> jni::errors::Result<Option<jstring>> {
            let Some(p) = path_from_env(env, &path) else {
                return Ok(None);
            };
            let json = metadata::parse_path_json(&p);
            let s = env.new_string(json)?;
            Ok(Some(s.into_raw()))
        })
        .resolve::<LogErrorAndDefault>()
        .unwrap_or(std::ptr::null_mut())
}

#[no_mangle]
pub extern "system" fn Java_com_kosic_app_backend_scanner_RustMetadata_nativeReadCover<'local>(
    mut unowned_env: EnvUnowned<'local>,
    _class: JClass<'local>,
    path: JString<'local>,
) -> jbyteArray {
    unowned_env
        .with_env(|env| -> jni::errors::Result<Option<jbyteArray>> {
            let bytes = path_from_env(env, &path)
                .map(|p| metadata::read_cover(&p))
                .unwrap_or_default();
            let arr = env.byte_array_from_slice(&bytes)?;
            Ok(Some(arr.into_raw().cast()))
        })
        .resolve::<LogErrorAndDefault>()
        .unwrap_or(std::ptr::null_mut())
}

// ============================================================================
// Native Audio DSP JNI (`com.kosic.app.backend.dsp.RustAudioBridge`)
// ============================================================================

fn dsp_from_handle<'a>(handle: jlong) -> Option<&'a Mutex<DeckDsp>> {
    if handle == 0 {
        return None;
    }
    let ptr = handle as *const Mutex<DeckDsp>;
    // SAFETY: Handles are created exclusively via `nativeCreateDsp` and
    // remain valid until `nativeDestroyDsp` is invoked by the owner.
    unsafe { ptr.as_ref() }
}

#[no_mangle]
pub extern "system" fn Java_com_kosic_app_backend_dsp_RustAudioBridge_nativeCreateDsp<'local>(
    mut unowned_env: EnvUnowned<'local>,
    _class: JClass<'local>,
) -> jlong {
    unowned_env
        .with_env(|_env| -> jni::errors::Result<jlong> {
            let boxed = Box::new(Mutex::new(DeckDsp::new()));
            Ok(Box::into_raw(boxed) as jlong)
        })
        .resolve::<LogErrorAndDefault>()
}

#[no_mangle]
pub extern "system" fn Java_com_kosic_app_backend_dsp_RustAudioBridge_nativeDestroyDsp<'local>(
    mut unowned_env: EnvUnowned<'local>,
    _class: JClass<'local>,
    handle: jlong,
) {
    unowned_env
        .with_env(|_env| -> jni::errors::Result<()> {
            if handle != 0 {
                let ptr = handle as *mut Mutex<DeckDsp>;
                // SAFETY: Caller transfers ownership back to Rust exactly once.
                unsafe {
                    let _ = Box::from_raw(ptr);
                }
            }
            Ok(())
        })
        .resolve::<LogErrorAndDefault>()
}

#[no_mangle]
pub extern "system" fn Java_com_kosic_app_backend_dsp_RustAudioBridge_nativeConfigure<'local>(
    mut unowned_env: EnvUnowned<'local>,
    _class: JClass<'local>,
    handle: jlong,
    sample_rate: jint,
    channels: jint,
) {
    unowned_env
        .with_env(|_env| -> jni::errors::Result<()> {
            if let Some(lock) = dsp_from_handle(handle) {
                if let Ok(mut dsp) = lock.lock() {
                    dsp.configure(sample_rate.max(8_000) as u32, channels.max(1) as usize);
                }
            }
            Ok(())
        })
        .resolve::<LogErrorAndDefault>()
}

#[no_mangle]
pub extern "system" fn Java_com_kosic_app_backend_dsp_RustAudioBridge_nativeFlush<'local>(
    mut unowned_env: EnvUnowned<'local>,
    _class: JClass<'local>,
    handle: jlong,
) {
    unowned_env
        .with_env(|_env| -> jni::errors::Result<()> {
            if let Some(lock) = dsp_from_handle(handle) {
                if let Ok(mut dsp) = lock.lock() {
                    dsp.flush();
                }
            }
            Ok(())
        })
        .resolve::<LogErrorAndDefault>()
}

#[no_mangle]
pub extern "system" fn Java_com_kosic_app_backend_dsp_RustAudioBridge_nativeUpdateEq<'local>(
    mut unowned_env: EnvUnowned<'local>,
    _class: JClass<'local>,
    handle: jlong,
    enabled: jint,
    preamp_db: jfloat,
    bands_array: JFloatArray<'local>,
    bass_db: jfloat,
    treble_db: jfloat,
    balance: jfloat,
    limiter_enabled: jint,
) {
    unowned_env
        .with_env(|env| -> jni::errors::Result<()> {
            let Some(lock) = dsp_from_handle(handle) else {
                return Ok(());
            };
            let mut bands = [0.0f32; 10];
            if let Ok(len) = bands_array.len(env) {
                let copy_len = (len as usize).min(10);
                if copy_len > 0 {
                    let _ = bands_array.get_region(env, 0, &mut bands[..copy_len]);
                }
            }
            if let Ok(mut dsp) = lock.lock() {
                dsp.update_eq(EqParams {
                    enabled: enabled != 0,
                    preamp_db,
                    bands_db: bands,
                    bass_db,
                    treble_db,
                    balance,
                    limiter_enabled: limiter_enabled != 0,
                });
            }
            Ok(())
        })
        .resolve::<LogErrorAndDefault>()
}

#[no_mangle]
pub extern "system" fn Java_com_kosic_app_backend_dsp_RustAudioBridge_nativeUpdateTransition<'local>(
    mut unowned_env: EnvUnowned<'local>,
    _class: JClass<'local>,
    handle: jlong,
    bass_cut: jfloat,
    bass_crossover_hz: jfloat,
    filter_sweep: jfloat,
) {
    unowned_env
        .with_env(|_env| -> jni::errors::Result<()> {
            if let Some(lock) = dsp_from_handle(handle) {
                if let Ok(mut dsp) = lock.lock() {
                    dsp.update_transition(bass_cut, bass_crossover_hz, filter_sweep);
                }
            }
            Ok(())
        })
        .resolve::<LogErrorAndDefault>()
}

#[no_mangle]
pub extern "system" fn Java_com_kosic_app_backend_dsp_RustAudioBridge_nativeProcessPcm16<'local>(
    mut unowned_env: EnvUnowned<'local>,
    _class: JClass<'local>,
    handle: jlong,
    buffer: JByteBuffer<'local>,
    byte_count: jint,
) -> jfloat {
    unowned_env
        .with_env(|env| -> jni::errors::Result<Option<jfloat>> {
            let Some(lock) = dsp_from_handle(handle) else {
                return Ok(None);
            };
            if byte_count <= 0 {
                return Ok(None);
            }
            let ptr = env.get_direct_buffer_address(&buffer)?;
            if ptr.is_null() {
                return Ok(None);
            }
            let cap = env.get_direct_buffer_capacity(&buffer)?;
            let len = (byte_count as usize).min(cap as usize);
            if len == 0 {
                return Ok(None);
            }
            // SAFETY: Direct ByteBuffer memory is valid for `cap` bytes during the JNI call.
            let bytes = unsafe { slice::from_raw_parts_mut(ptr as *mut u8, len) };
            let rms = match lock.lock() {
                Ok(mut dsp) => dsp.process_pcm16_in_place(bytes),
                Err(_) => -96.0,
            };
            Ok(Some(rms))
        })
        .resolve::<LogErrorAndDefault>()
        .unwrap_or(-96.0)
}

#[no_mangle]
pub extern "system" fn Java_com_kosic_app_backend_dsp_RustAudioBridge_nativeProcessPcmFloat<'local>(
    mut unowned_env: EnvUnowned<'local>,
    _class: JClass<'local>,
    handle: jlong,
    buffer: JByteBuffer<'local>,
    byte_count: jint,
) -> jfloat {
    unowned_env
        .with_env(|env| -> jni::errors::Result<Option<jfloat>> {
            let Some(lock) = dsp_from_handle(handle) else {
                return Ok(None);
            };
            if byte_count <= 0 {
                return Ok(None);
            }
            let ptr = env.get_direct_buffer_address(&buffer)?;
            if ptr.is_null() {
                return Ok(None);
            }
            let cap = env.get_direct_buffer_capacity(&buffer)?;
            let len = (byte_count as usize).min(cap as usize);
            if len == 0 {
                return Ok(None);
            }
            // SAFETY: Direct ByteBuffer memory is valid for `cap` bytes during the JNI call.
            let bytes = unsafe { slice::from_raw_parts_mut(ptr as *mut u8, len) };
            let rms = match lock.lock() {
                Ok(mut dsp) => dsp.process_pcm_float_in_place(bytes),
                Err(_) => -96.0,
            };
            Ok(Some(rms))
        })
        .resolve::<LogErrorAndDefault>()
        .unwrap_or(-96.0)
}
