# Instalasi & Konfigurasi — ReviveMeReplica

## 1. Yang Anda butuhkan untuk build

- JDK **21** (sesuai target Paper 1.21.1)
- Koneksi internet **sekali** saat build pertama (Gradle perlu mengunduh
  `paperweight-userdev` dan dev-bundle Paper 1.21.1 dari repo resmi PaperMC —
  ini terjadi otomatis, bukan langkah manual)
- Tidak perlu menginstal Paper/Spigot server untuk build-nya sendiri

## 2. Cara build

Dari folder root proyek (yang berisi `build.gradle.kts`):

```bash
./gradlew build
```

(Windows: `gradlew.bat build`. Belum ada `gradlew`/`gradlew.bat` wrapper
script di paket ini — jalankan `gradle wrapper` sekali terlebih dahulu kalau
Anda sudah punya Gradle terpasang, atau unduh Gradle 8.x dan jalankan
`gradle wrapper` untuk membuatkannya.)

Build pertama akan lebih lama (mengunduh & memproses dev-bundle Paper
1.21.1, ukurannya cukup besar). Build berikutnya jauh lebih cepat karena
sudah di-cache.

Hasil akhir ada di `build/libs/`. Ambil file `ReviveMeReplica-1.0.0.jar`
(bukan yang bersuffix `-sources` atau `-javadoc` kalau ada).

## 3. Instalasi di server

1. Hentikan server (atau pastikan belum pernah memasang ReviveMe versi lama
   secara bersamaan — copot dulu jar ReviveMe lama dari folder `plugins/`).
2. Salin `ReviveMeReplica-1.0.0.jar` ke folder `plugins/`.
3. (Opsional tapi disarankan) Kalau Anda punya `config.yml` lama dari
   ReviveMe asli yang sudah dikustomisasi, **jangan langsung ditimpakan
   begitu saja** — skema key-nya dibuat identik, tapi ada beberapa
   penyesuaian format teks (lihat bagian 4 di bawah). Salin nilai per-key
   secara manual ke `config.yml` baru.
4. Jalankan server. Cek log console saat start — kalau NMS pose-broadcaster
   gagal aktif, akan ada WARNING jelas di console (lihat
   `03-LAPORAN-PENGUJIAN-DAN-KETERBATASAN.md`).
5. `/reviveme reload` kalau Anda mengubah config tanpa restart.

## 4. Perbedaan format dari config ReviveMe asli yang perlu diperhatikan

- **Teks pesan/scoreboard/title sekarang format MiniMessage**, bukan kode
  warna `&` lama. Kalau Anda mengkustomisasi teks, pakai tag seperti
  `<red>`, `<b>`, `<hud_aksen>`, bukan `&c`, `&l`, dst.
- **Palet warna HUD baru** (`hud.colorDasar` / `hud.colorAksen` /
  `hud.colorTeks`) — ini bagian yang Anda minta ditambahkan (skema
  cokelat/emas/putih). Ganti nilai hex-nya kalau mau skema warna lain.
- Semua **key lain (nama, default value, struktur) sengaja dibuat identik**
  dengan `config.yml` ReviveMe asli — lihat
  `01-ANALISIS-PLUGIN-ASLI.md` bagian 5 untuk tabel referensi lengkapnya.

## 5. Permission

Node permission sama persis dengan yang dipakai ReviveMe asli
(`ReviveMe.reload`, `ReviveMe.revive.others`, `ReviveMe.down.others`,
`ReviveMe.debug`, `ReviveMe.reliving`, `ReviveMe.shotdown`,
`ReviveMe.ItemStealPlayer`, `ReviveMe.ItemStealVictim`) — kalau Anda sudah
punya grup LuckPerms/permission plugin lain yang dikonfigurasi untuk
ReviveMe lama, **tidak perlu diubah**, seharusnya langsung kompatibel.

## 6. Soft-depend (CrackShot / QualityArmory / Citizens)

- **Citizens**: sudah berfungsi penuh (NPC tidak akan ikut ter-trigger
  sebagai "pemain yang down").
- **CrackShot** / **QualityArmory**: kerangka deteksi plugin & config sudah
  terpasang, tapi pembatalan tembakan senjata dari kedua plugin ini **belum
  diverifikasi** — lihat `03-LAPORAN-PENGUJIAN-DAN-KETERBATASAN.md` poin 3
  untuk detail dan cara melengkapinya.
