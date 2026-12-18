use jni::objects::JClass;
use jni::sys::jstring;
use jni::JNIEnv;
use serde::{Deserialize, Serialize};
use std::fs;

#[no_mangle]
pub extern "system" fn Java_in_nsaog_minepro_MainActivity_detectHardwareJson(
    env: JNIEnv,
    _class: JClass,
) -> jstring {
    let hw = detect_hardware();
    let json = serde_json::to_string(&hw).unwrap_or_else(|_| "{}".to_string());
    env.new_string(json)
        .map(|s| s.into_raw())
        .unwrap_or(std::ptr::null_mut())
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct HardwareProfile {
    pub total_ram_mb: u64,
    pub recommended_mc_ram_mb: u32,
    pub cpu_arch: String,
    pub gpu_vendor: String,
    pub renderer_mode: String,
}

pub fn detect_hardware() -> HardwareProfile {
    let total_ram_mb = read_total_ram_mb().unwrap_or(4096);
    let recommended_mc_ram_mb = if total_ram_mb <= 2200 {
        800
    } else if total_ram_mb <= 3500 {
        1200
    } else if total_ram_mb <= 4500 {
        1800
    } else if total_ram_mb <= 6500 {
        2600
    } else {
        3500
    };

    let cpu_arch = std::env::consts::ARCH.to_string();
    let gpu_vendor = detect_gpu_vendor();
    let renderer_mode = if gpu_vendor.contains("Adreno") {
        "angle_vulkan_adreno".to_string()
    } else if gpu_vendor.contains("Mali") {
        "gl4es_mali".to_string()
    } else {
        "gl4es_compat".to_string()
    };

    HardwareProfile {
        total_ram_mb,
        recommended_mc_ram_mb,
        cpu_arch,
        gpu_vendor,
        renderer_mode,
    }
}

fn read_total_ram_mb() -> Option<u64> {
    let meminfo = fs::read_to_string("/proc/meminfo").ok()?;
    for line in meminfo.lines() {
        if let Some(rest) = line.strip_prefix("MemTotal:") {
            let kb: u64 = rest.split_whitespace().next()?.parse().ok()?;
            return Some(kb / 1024);
        }
    }
    None
}

fn detect_gpu_vendor() -> String {
    if let Ok(soc) = fs::read_to_string("/sys/devices/soc0/family") {
        if !soc.trim().is_empty() {
            return format!("Snapdragon ({})", soc.trim());
        }
    }
    if std::path::Path::new("/dev/kgsl-3d0").exists() {
        return "Adreno (Qualcomm Snapdragon)".to_string();
    }
    if std::path::Path::new("/dev/mali0").exists() {
        return "Mali (MediaTek / Exynos)".to_string();
    }
    "Generic OpenGL ES".to_string()
}
