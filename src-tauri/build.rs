fn main() {
    // آیکون exe را صریحاً مشخص می‌کنیم (مستقل از تشخیص خودکار از tauri.conf.json)
    println!("cargo:rerun-if-changed=icons/ravand.ico");
    println!("cargo:rerun-if-changed=tauri.conf.json");
    let attrs = tauri_build::Attributes::new()
        .windows_attributes(tauri_build::WindowsAttributes::new().window_icon_path("icons/ravand.ico"));
    tauri_build::try_build(attrs).expect("tauri-build failed");
}
