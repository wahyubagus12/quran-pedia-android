# Quran Pedia for Android

Aplikasi Android native murni (Kotlin + Gradle Kotlin DSL + XML/ViewBinding-style programmatic views + Material 3 + AndroidX) untuk ibadah harian: Al-Qur'an 114 surah / 30 juz / 6.236 ayat, dzikir, jadwal shalat (Adhan, Fajri 20° / Isya 18°, ikhtiyat +2 menit, Imsak −10 menit), kiblat, audio murottal, dan pengingat.

## Arsitektur

- `app/src/main/assets/quran_data/` — data Qur'an terverifikasi hasil `scripts/fetch_quran_data.py` (EQuran.id API v2 Kemenag RI + verifikasi Juz dari AlQuran.cloud, asersi 114 surah / 6.236 ayat / 30 juz / surah 112–114 Makkiyah).
- `app/src/main/java/com/quranpedia/android/`
  - `QuranRepo.kt` — pembaca aset surah/juz/ayat/qori + Ayat Hari Ini deterministik + pencarian lintas ayat.
  - `Db.kt` — SQLiteOpenHelper: riwayat baca, penanda (catatan/tag), dzikir pribadi, pelacak ibadah, target khatam.
  - `Prayers.kt` — jadwal shalat (Adhan), zona waktu otomatis WIB/WITA/WIT + override, arah kiblat & jarak Ka'bah.
  - `PlayerService.kt` — pemutar audio foreground + notifikasi + fallback everyayah.com + kecepatan/ulangi/sleep timer.
  - `Alarms.kt` — AlarmManager exact + fallback, `PrayerAlarmReceiver`, `BootReceiver` (BOOT_COMPLETED / TIMEZONE_CHANGED / TIME_SET).
  - `CapsuleOverlayService.kt`, `CompassView.kt`, `Ui.kt`, `Prefs.kt`.
  - Aktivitas: `MainActivity` (4 tab: Dzikir / Al-Qur'an / Shalat / Pengaturan + mini player), `ReaderActivity`, `SearchActivity`, `ToolsActivity`, `AboutActivity`, `OnboardingActivity`.
- `app/src/main/res/values/strings.xml` (English), `values-in` & `values-id` (Indonesia), `values-ar` (Arab/RTL).
- Font Arab: `amiri_regular.ttf`, `scheherazade_new.ttf` (OFL) di `res/font/`.
- Ikon launcher: `res/mipmap-*dpi/ic_launcher.png` (dari desain yang disediakan pengguna).

## Sumber data & lisensi

EQuran.id API v2 (Kemenag RI), AlQuran.cloud (quran-uthmani), Hisn al-Muslim, Adhan (batoulapps), font Amiri & Scheherazade New.

## Build

```bash
python3 scripts/fetch_quran_data.py   # wajib; build gagal bila data tidak lolos verifikasi
./gradlew assembleDebug --no-daemon
```

Untuk rilis lokal: `bash tooling/build_apk.sh` membangun APK via aapt2 + kotlinc + d8 + apksigner (dipakai pada host aarch64).

Kredit Pengembang: **RizkianProjectAstute**.
