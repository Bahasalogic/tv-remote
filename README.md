# 📺 TV Remote App — Tanpa Server/PC

Remote control Android TV langsung dari HP lewat WiFi.
Sistem mirip CetusPlay: **2 APK**, tidak butuh PC/server eksternal.

---

## 🏗️ Arsitektur

```
HP (phone-app) ──── WiFi ──── TV (tv-app)
       │                           │
  UI Remote                  Server TCP/UDP
  TCP client                 Eksekusi keyevent
  UDP discovery              Broadcast discovery
```

**Protokol:**
- **UDP port 9998** → HP broadcast "DISCOVER_TV", TV balas dengan IP & nama
- **TCP port 9999** → HP kirim perintah, TV eksekusi

---

## 📁 Struktur Project

```
tv-remote/
├── .github/workflows/build-apk.yml   ← Auto build KEDUA APK di GitHub
├── phone-app/                         ← APK untuk HP (remote controller)
│   └── app/src/main/java/.../
│       ├── MainActivity.java          ← UI remote lengkap
│       └── TvConnection.java          ← Handler TCP + UDP
└── tv-app/                            ← APK untuk TV (server)
    └── app/src/main/java/.../
        ├── MainActivity.java          ← Tampilan IP di TV
        ├── RemoteServerService.java   ← Server TCP + UDP (background)
        └── BootReceiver.java          ← Auto-start saat TV nyala
```

---

## 🚀 Cara Deploy

### Langkah 1 — Upload ke GitHub

```bash
# Di VSCode terminal:
cd tv-remote
git init
git add .
git commit -m "Initial commit"
git branch -M main

# Buat repo baru di github.com dulu, lalu:
git remote add origin https://github.com/USERNAME/tv-remote.git
git push -u origin main
```

### Langkah 2 — Download APK dari GitHub Actions

1. Buka repo di GitHub
2. Klik tab **Actions**
3. Tunggu build selesai ✅ (~5-10 menit)
4. Klik workflow yang sudah selesai
5. Scroll ke **Artifacts**:
   - Download **TVRemote-TV-apk** → install di TV
   - Download **TVRemote-PHONE-apk** → install di HP

### Langkah 3 — Install di TV

1. Pindah APK ke flashdisk / download langsung di TV
2. Di TV: Settings → Security → **Unknown Sources** → ON
3. Install `app-debug.apk` (TV app)
4. Buka app → lihat **IP Address TV** yang tampil di layar

### Langkah 4 — Install di HP

1. Install APK phone di HP
2. Aktifkan **Install dari sumber tidak dikenal**
3. Buka app **TV Remote**

### Langkah 5 — Pakai!

**Cara 1 — Otomatis (Scan):**
- Pastikan HP & TV satu WiFi
- Tekan tombol **Scan** → app cari TV otomatis
- Pilih TV → Konek → selesai!

**Cara 2 — Manual:**
- Lihat IP di layar TV
- Ketik IP di kolom koneksi HP
- Tekan **Konek**

---

## 🔧 Fitur Lengkap

| Fitur | Keterangan |
|---|---|
| Auto Discovery | Scan otomatis TV di jaringan WiFi |
| Navigasi | ↑↓←→ + OK + Back + Home + Menu |
| Power/Mute/Sleep | Kontrol daya TV |
| Volume & Channel | Naik/turun volume dan channel |
| Shortcut Apps | YouTube, Netflix, Spotify, Settings |
| Input Teks | Ketik dari HP, muncul di TV |
| Simpan IP | IP tersimpan otomatis |
| Vibrate | Feedback getar tiap tombol |
| Auto-start | Server TV nyala otomatis saat TV boot |

---

## ❓ Troubleshoot

**TV tidak ditemukan saat Scan**
→ Pastikan TV app sudah berjalan di TV
→ HP dan TV harus satu jaringan WiFi
→ Coba matikan firewall di router

**Tombol tidak merespons**
→ Beberapa TV butuh permission tambahan
→ Di TV: Settings → Apps → TV Remote Server → Permissions → aktifkan semua

**APK tidak bisa diinstall di TV**
→ Aktifkan Unknown Sources / Install Unknown Apps di TV settings
→ Coba via file manager TV
