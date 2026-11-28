# Laporan Pengujian & Keterbatasan — ReviveMeReplica

Sesuai aturan #9 dan #10 di brief Anda ("jangan menyembunyikan error,
keterbatasan, maupun bagian yang belum diuji" dan "jangan menyatakan bahwa
pengujian berhasil apabila belum benar-benar dilakukan"), berikut laporan
yang sejujurnya.

## Status pengujian: BELUM DIJALANKAN DI SERVER SUNGGUHAN

Lingkungan kerja saya untuk proyek ini **tidak punya akses internet maupun
Paper/Spigot server untuk dijalankan**, sehingga saya **tidak bisa**:

- Mengunduh dependency `paperweight-userdev` / dev-bundle Paper 1.21.1
- Mengompilasi proyek ini (`./gradlew build`)
- Menjalankan server test untuk mengamati perilaku sungguhan
- Mengonfirmasi tidak ada exception saat runtime

Yang **sudah** saya lakukan sebagai pengganti sebisa mungkin:

- Pembacaan menyeluruh source asli (bukan tebakan) — lihat
  `01-ANALISIS-PLUGIN-ASLI.md`
- Penulisan setiap kelas dengan logika lengkap (bukan placeholder/pseudocode)
- Pemeriksaan keseimbangan tanda kurung/kurawal di semua file `.java` secara
  terprogram (tidak ada yang tidak seimbang)
- Peninjauan ulang manual logika tiap kelas terhadap spesifikasi di dokumen
  analisis

**Build & uji sungguhan di server Anda adalah langkah WAJIB sebelum dipakai
di server produksi.** Di bawah ini daftar titik yang paling mungkin perlu
penyesuaian satu-baris kalau ada error saat build/run.

## 1. Titik paling berisiko: `Entity.DATA_POSE` (nms/PoseBroadcaster.java)

Field internal Minecraft yang dipakai untuk memaksa pose "berenang/merayap"
tersiar ke pemain lain. Saya menulisnya berdasarkan ingatan saya terhadap
mapping Mojang untuk rentang versi ini, **bukan hasil cek langsung ke dev
bundle 1.21.1** (tidak bisa, tanpa internet). Kalau nama field ini meleset:

- Plugin **tetap menyala normal** (tidak crash)
- Akan muncul **WARNING jelas di console** saat start:
  `"Tidak bisa mengaktifkan penguat pose..."`
- Fitur inti status "down" tetap berfungsi (karena `Player#setSwimming()`
  API publik tetap dipanggil terpisah) — yang hilang **hanya** penguatan
  visual tambahan, bukan mekanisme inti
- Perbaikannya: kirim saya isi pesan warning lengkap (ada nama field yang
  dicari), saya sesuaikan satu baris di `PoseBroadcaster.java`

## 2. Kemungkinan kedua: `Attribute.MAX_HEALTH` (ReviveManager.java, `completeRevive`)

Minecraft 1.20.5/1.21 mengubah sistem atribut jadi berbasis registry, dan
nama konstanta lama (`GENERIC_MAX_HEALTH`) kemungkinan berganti jadi
`MAX_HEALTH`. Saya pakai `Attribute.MAX_HEALTH` berdasarkan ingatan saya
soal perubahan ini, **tapi tidak bisa memverifikasi lewat kompilasi nyata**.
Kalau ini salah, build akan gagal dengan pesan `cannot find symbol` yang
menyebut baris persisnya — gampang diperbaiki begitu Anda build dan kirim
pesan errornya.

## 3. Integrasi CrackShot & QualityArmory — SENGAJA BELUM LENGKAP

`CrackShotIntegration.java` dan `QualityArmoryIntegration.java` baru berisi
kerangka (deteksi plugin terpasang + pembacaan config), **belum benar-benar
membatalkan event tembakan** dari kedua plugin tersebut. Saya tidak punya
akses ke jar/API CrackShot maupun QualityArmory untuk memastikan nama kelas
event yang benar, dan saya tidak mau menebak (bisa jadi kelihatan benar di
kode tapi ternyata tidak pernah terpanggil). **Ini satu-satunya bagian dari
checklist parity yang dengan sengaja saya tunda**, bukan terlewat.

Kalau Anda memang memakai salah satu/keduanya dan fitur ini penting:
kirimkan saya jar plugin CrackShot/QualityArmory yang Anda pakai (atau
tautan dokumentasi API event-nya), nanti saya lengkapi bagian ini secara
presisi.

Default config untuk kedua integrasi ini (`enable: false`) berarti **tidak
berdampak kalau Anda tidak mengaktifkannya** — kalau diaktifkan, console
akan mencetak warning sekali mengingatkan bahwa pembatalan belum aktif,
bukan diam-diam gagal.

## 4. bStats (analytics) — SENGAJA TIDAK DISERTAKAN

Plugin asli memakai bStats untuk analytics anonim (plugin id 7751). Saya
tidak menyalin kelas `Metrics.java` resmi bStats dari ingatan karena berisiko
memasukkan versi API yang sudah usang/salah (bStats cukup sering memperbarui
kelas boilerplate mereka). Kalau Anda ingin analytics ini tetap ada, cara
paling aman adalah mengambil generator resmi di bstats.org/plugin/bukkit
(pilih "Bukkit"), lalu tempelkan kelas `Metrics.java` hasil generate itu ke
`src/main/java/com/revivemereplica/util/` dan panggil
`new Metrics(this, <id-baru-Anda>);` di `onEnable()` — saya sengaja tidak
dipakaikan ID 7751 milik ReviveMe asli, karena itu bukan plugin ini.

## 5. Yang SUDAH direplikasi dan saya cukup yakin benar

Mekanisme inti (bagian ini murni API publik Bukkit/Paper yang stabil dan
sudah lama ada, risiko salahnya jauh lebih kecil daripada 3 poin di atas):
trigger masuk status down, barrier block client-side, timer kematian &
invulnerability, trigger revive lewat sneak-toggle + radius 1 blok, progress
bar/particle/sound selama revive, force death dengan totem asli dihormati
(lewat `damage()` + `EntityResurrectEvent` bawaan vanilla, BUKAN logika totem
tulisan tangan seperti plugin asli — pilihan desain ini saya catat secara
sadar di kode, lihat komentar `forceDeath()`), blokir command/sprint/bow/
glide/mount selama down, item-steal opsional, world enable/disable list,
command & permission, serta `ReviveApi` statis.

## 6. Checklist ringkas

| Bagian | Status |
|---|---|
| Analisis plugin asli | Selesai |
| Rancangan & keputusan desain | Selesai (disetujui Anda) |
| Source code Java | Selesai, lengkap, tanpa placeholder |
| Build jar nyata | **Belum** — perlu Anda jalankan sendiri (lihat dok instalasi) |
| Uji fungsi di server sungguhan | **Belum dilakukan** |
| Uji kondisi ekstrem (disconnect, restart, dll) | **Belum dilakukan** — logika sudah ditulis sesuai bagian 3.8 analisis, tapi belum dibuktikan jalan di server nyata |
| Integrasi CrackShot/QualityArmory | Sengaja ditunda, lihat poin 3 |
| bStats | Sengaja tidak disertakan, lihat poin 4 |

**Kesimpulan jujur: ini adalah source code lengkap siap-build, bukan plugin
yang sudah terbukti jalan.** Mohon build dan uji di server test dulu sebelum
dipasang ke server produksi, dan beri tahu saya hasilnya (terutama pesan
error apa pun saat build/start) supaya bisa langsung saya perbaiki.
