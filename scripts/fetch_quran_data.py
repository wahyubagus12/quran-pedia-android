#!/usr/bin/env python3
"""Download & verify Qur'an, Juz and dzikir reference data into app/src/main/assets/quran_data.

Sources:
  - EQuran.id API v2 (Kemenag RI)      : 114 surah + ayat + audio per qori
  - AlQuran.cloud (quran-uthmani)      : 30 juz boundary verification
  - Hisn al-Muslim (public JSON)       : dzikir reference (optional, never fabricated)

The build FAILS (sys.exit(1)) when any integrity check fails.
"""
from __future__ import annotations

import json
import os
import sys
import time
import urllib.error
import urllib.request

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "app", "src", "main", "assets", "quran_data")

EQURAN_LIST = "https://equran.id/api/v2/surat"
EQURAN_SURAH = "https://equran.id/api/v2/surat/{n}"
ALQURAN_JUZ = "https://api.alquran.cloud/v1/quran/quran-uthmani"
HISN_URL = "https://raw.githubusercontent.com/rn0x/HisnElmoslem_App/master/HisnElmoslem_App/Resources/hisn.json"

QORI_NAMES = {
    "01": "Abdullah Al-Juhany",
    "02": "Abdul Muhsin Al-Qasim",
    "03": "Abdurrahman as-Sudais",
    "04": "Ibrahim Al-Dossari",
    "05": "Misyari Rasyid Al-Afasi",
    "06": "Yasser Al-Dosari",
}

EXPECTED_SURAH = 114
EXPECTED_AYAT = 6236
EXPECTED_JUZ = list(range(1, 31))
MAKKIYAH_FINAL = (112, 113, 114)


def fetch_json(url: str, attempts: int = 4):
    last = None
    for i in range(attempts):
        try:
            req = urllib.request.Request(url, headers={"User-Agent": "QuranPedia-DataFetcher/1.0"})
            with urllib.request.urlopen(req, timeout=45) as r:
                return json.loads(r.read().decode("utf-8"))
        except Exception as exc:  # noqa: BLE001
            last = exc
            time.sleep(1.5 * (i + 1))
    raise RuntimeError("Gagal mengunduh %s: %s" % (url, last))


def clean_html(text: str) -> str:
    out, deep = [], 0
    for ch in text or "":
        if ch == "<":
            deep += 1
        elif ch == ">":
            deep = max(0, deep - 1)
        elif deep == 0:
            out.append(ch)
    return "".join(out).strip()


def fail(msg: str) -> None:
    print("[fetch_quran_data] GAGAL: %s" % msg, file=sys.stderr)
    sys.exit(1)


def main() -> None:
    os.makedirs(OUT, exist_ok=True)

    listing = fetch_json(EQURAN_LIST)
    surahs = (listing or {}).get("data") or []
    if len(surahs) != EXPECTED_SURAH:
        fail("jumlah surah %d != %d" % (len(surahs), EXPECTED_SURAH))

    surah_index = []
    total_ayat = 0

    for item in sorted(surahs, key=lambda s: s.get("nomor", 0)):
        nomor = int(item["nomor"])
        if nomor < 1 or nomor > EXPECTED_SURAH:
            fail("nomor surah tidak valid: %r" % nomor)
        detail = fetch_json(EQURAN_SURAH.format(n=nomor))
        data = (detail or {}).get("data")
        if not data:
            fail("detail surah %d kosong" % nomor)
        ayat_raw = data.get("ayat") or []
        if not ayat_raw:
            fail("surah %d tidak memiliki ayat" % nomor)
        if len(ayat_raw) != int(data.get("jumlahAyat") or 0):
            fail("jumlahAyat surah %d tidak cocok dengan daftar ayat" % nomor)

        ayat_out = []
        for a in ayat_raw:
            arab = (a.get("teksArab") or "").strip()
            latin = (a.get("teksLatin") or "").strip()
            arti = (a.get("teksIndonesia") or "").strip()
            if not arab or not latin or not arti:
                fail("field kosong pada surah %d ayat %s" % (nomor, a.get("nomorAyat")))
            ayat_out.append({
                "nomorAyat": int(a["nomorAyat"]),
                "teksArab": arab,
                "teksLatin": latin,
                "teksIndonesia": arti,
                "audio": a.get("audio") or {},
            })
        total_ayat += len(ayat_out)

        tempat = (data.get("tempatTurun") or "").strip()
        if tempat.lower() not in ("mekah", "madinah"):
            fail("tempatTurun tidak dikenal pada surah %d: %r" % (nomor, tempat))
        nama_latin = (data.get("namaLatin") or "").strip()
        arti = (data.get("arti") or "").strip()
        if not nama_latin or not arti:
            fail("namaLatin/arti kosong pada surah %d" % nomor)

        surah_index.append({
            "nomor": nomor,
            "nama": (data.get("nama") or "").strip(),
            "namaLatin": nama_latin,
            "jumlahAyat": len(ayat_out),
            "tempatTurun": "Makkiyah" if tempat.lower() == "mekah" else "Madaniyah",
            "arti": arti,
            "deskripsi": clean_html(data.get("deskripsi") or ""),
            "audioFull": data.get("audioFull") or {},
        })

        with open(os.path.join(OUT, "surah_%03d.json" % nomor), "w", encoding="utf-8") as f:
            json.dump({
                "nomor": nomor,
                "nama": (data.get("nama") or "").strip(),
                "namaLatin": nama_latin,
                "jumlahAyat": len(ayat_out),
                "tempatTurun": "Makkiyah" if tempat.lower() == "mekah" else "Madaniyah",
                "arti": arti,
                "ayat": ayat_out,
            }, f, ensure_ascii=False, separators=(",", ":"))

    if total_ayat != EXPECTED_AYAT:
        fail("total ayat %d != %d" % (total_ayat, EXPECTED_AYAT))

    for n in MAKKIYAH_FINAL:
        rec = next((s for s in surah_index if s["nomor"] == n), None)
        if rec is None or rec["tempatTurun"] != "Makkiyah":
            fail("Surah %d harus Makkiyah" % n)

    for rec in surah_index:
        if not rec["nama"] or not rec["namaLatin"] or not rec["arti"]:
            fail("metadata surah %d tidak lengkap" % rec["nomor"])

    # ---- Juz verification against AlQuran.cloud (quran-uthmani) ----
    cloud = fetch_json(ALQURAN_JUZ)
    cloud_surahs = (((cloud or {}).get("data") or {}).get("surahs")) or []
    if len(cloud_surahs) != EXPECTED_SURAH:
        fail("AlQuran.cloud mengembalikan %d surah" % len(cloud_surahs))
    juz_map: dict[int, dict] = {}
    cloud_ayat = 0
    for s in cloud_surahs:
        for ay in s.get("ayahs") or []:
            cloud_ayat += 1
            j = int(ay.get("juz") or 0)
            if j < 1 or j > 30:
                fail("nomor juz tidak valid: %r" % j)
            rec = juz_map.setdefault(j, {
                "juz": j,
                "startSurah": int(s["number"]),
                "startAyat": int(ay["numberInSurah"]),
                "endSurah": int(s["number"]),
                "endAyat": int(ay["numberInSurah"]),
                "ayahCount": 0,
            })
            rec["endSurah"] = int(s["number"])
            rec["endAyat"] = int(ay["numberInSurah"])
            rec["ayahCount"] += 1
    if cloud_ayat != EXPECTED_AYAT:
        fail("AlQuran.cloud total ayat %d != %d" % (cloud_ayat, EXPECTED_AYAT))
    if sorted(juz_map.keys()) != EXPECTED_JUZ:
        fail("juz tidak lengkap 1..30: %r" % sorted(juz_map.keys()))

    juz_index = []
    for j in EXPECTED_JUZ:
        rec = juz_map[j]
        if rec["ayahCount"] <= 0:
            fail("juz %d kosong" % j)
        juz_index.append({
            "juz": j,
            "startSurah": rec["startSurah"],
            "startAyat": rec["startAyat"],
            "endSurah": rec["endSurah"],
            "endAyat": rec["endAyat"],
            "ayahCount": rec["ayahCount"],
        })

    with open(os.path.join(OUT, "surah_index.json"), "w", encoding="utf-8") as f:
        json.dump({"totalSurah": EXPECTED_SURAH, "totalAyat": total_ayat, "surah": surah_index},
                  f, ensure_ascii=False, separators=(",", ":"))
    with open(os.path.join(OUT, "juz_index.json"), "w", encoding="utf-8") as f:
        json.dump({"totalJuz": 30, "juz": juz_index}, f, ensure_ascii=False, separators=(",", ":"))
    with open(os.path.join(OUT, "qori.json"), "w", encoding="utf-8") as f:
        json.dump({"qori": [{"id": k, "nama": v} for k, v in sorted(QORI_NAMES.items())]},
                  f, ensure_ascii=False, separators=(",", ":"))

    # ---- Dzikir reference (Hisn al-Muslim). Never fabricate Arabic text. ----
    dzikir = {"source": "Hisn al-Muslim", "synced": False, "items": []}
    try:
        hisn = fetch_json(HISN_URL, attempts=2)
        chapters = hisn if isinstance(hisn, list) else (hisn.get("data") or [])
        items = []
        for ch in chapters:
            title = (ch.get("title") or ch.get("category") or "").strip()
            if not title:
                continue
            texts = []
            for arr in ch.get("array") or []:
                txt = (arr.get("text") or "").strip()
                cnt = arr.get("count") or ""
                if txt:
                    texts.append({"text": clean_html(txt), "count": str(cnt), "audio": arr.get("audio") or ""})
            if texts:
                items.append({"kategori": title, "dzikir": texts})
        if not items:
            raise RuntimeError("Hisn al-Muslim tidak berisi item")
        dzikir = {"source": "Hisn al-Muslim", "synced": True, "items": items}
    except Exception as exc:  # noqa: BLE001
        print("[fetch_quran_data] Peringatan: sinkronisasi Hisn al-Muslim gagal: %s" % exc, file=sys.stderr)
    with open(os.path.join(OUT, "dzikir_hisn.json"), "w", encoding="utf-8") as f:
        json.dump(dzikir, f, ensure_ascii=False, separators=(",", ":"))

    print("[fetch_quran_data] OK surah=%d ayat=%d juz=%d dzikir=%d" % (
        len(surah_index), total_ayat, len(juz_index), len(dzikir["items"])))


if __name__ == "__main__":
    main()
