# Analisis Plugin ReviveMe Asli (v0.4.4) — Dasar Pengembangan Replika Paper 1.21.1

> Dokumen ini disusun berdasarkan pembacaan langsung terhadap isi `ReviveMe.jar` yang
> dilampirkan. Secara kebetulan, jar tersebut membundel **source code Java lengkap**
> di sampingnya (bukan hanya `.class`), sehingga analisis di bawah ini didasarkan pada
> pembacaan alur logika sesungguhnya, bukan tebakan dari nama file/class saja.
> Semua penjelasan ditulis ulang dengan kata-kata sendiri; tidak ada blok kode asli
> yang disalin ke dokumen ini — ini murni spesifikasi perilaku untuk dijadikan acuan
> implementasi baru yang bersih (clean reimplementation).

---

## 1. Ringkasan Plugin Asli

| Item | Nilai |
|---|---|
| Nama | ReviveMe |
| Author (package) | `com.hotmail.faviorivarola.ReviveMe` |
| Versi di dalam `plugin.yml` | `0.4.4` |
| `api-version` dideklarasikan | `1.14` |
| Tanggal compile class terakhir | 13 April 2022 |
| Main class | `ReviveMe` (extends `JavaPlugin`) |
| Command | `/reviveme` (alias `/re`) |
| Soft-depend | `CrackShot`, `Citizens`, `QualityArmory` |
| Analytics | bStats (plugin id `7751`) via `utils/Metrics.java` |
| Update checker | Memanggil `api.spigotmc.org` untuk resource id `78184` setiap start |

Dukungan versi server yang **benar-benar diimplementasikan** (dibuktikan dari folder
`version/` yang ada di dalam jar): `v1_13_R1`, `v1_13_R2`, `v1_14_R1`, `v1_15_R1`,
`v1_16_R1`, `v1_16_R2`, `v1_16_R3`, `v1_17_R1`, `v1_18_R1`. **Tidak ada implementasi untuk
`v1_18_R2` (MC 1.18.2) ke atas** — ini fakta penting, dibahas di bagian 9.

---

## 2. Arsitektur & Peran Tiap Kelas

Plugin ini **tidak** memakai GUI inventory sama sekali. Seluruh tampilan proses revive
dibangun dari kombinasi: **scoreboard sidebar + title/subtitle + action bar + sound +
particle**. Berikut peta kelasnya:

| Kelas | Peran |
|---|---|
| `ReviveMe` | Bootstrap plugin: `onEnable`/`onDisable`, migrasi default config lama→baru, registrasi command & listener, cek update, deteksi soft-depend aktif |
| `ReviveManager` | **Jantung logika** — state machine statis (semua field `static`), menyimpan seluruh status pemain (siapa sedang down, siapa sedang me-revive siapa, timer, scoreboard aktif), dan semua fungsi inti (`startPose`, `endPose`, `forceDeath`, `toggleRelive`, `countSeconds`, dst) |
| `EventsListener` | Semua hook event Bukkit: damage, move, quit, join, death, command, interact, sneak, teleport, bow/trident, mount, gliding, entity-target |
| `Commands` | Handler `/reviveme <help\|revive\|down\|reload\|debug\|mdisable>` |
| `AutoComplete` | Tab-completion untuk sub-command & nama pemain |
| `ReviveMeApi` | 6 method statis untuk dipakai plugin/scripting lain (mis. Skript) agar bisa memaksa down/revive pemain secara programatik |
| `CitizensListener` | Deteksi apakah entity adalah NPC Citizens (via metadata `"NPC"`), supaya NPC tidak ikut ter-trigger sebagai "pemain yang down" |
| `CrackShotListener` / `QualityArmoryListener` | Membatalkan event "siap tembak" dari plugin senjata tsb kalau shooter sedang down |
| `version/v1_13_R1` … `version/v1_18_R1` (2 kelas tiap versi: `SendPlay`, `ActionBarUtil`) | Implementasi versi-spesifik dari dua interface (`ISendPlay`, `IActionBarUtil`); dipilih runtime lewat `Class.forName` berdasarkan string paket CraftBukkit server (reflection) |
| `utils/Spigboard` + `SpigboardEntry` | Wrapper scoreboard custom (akal-akalan era lama untuk teks scoreboard panjang) |
| `utils/VectorUtils` | Helper cari pemain terdekat & arah hadap |
| `utils/Utils` | Helper ambil IP publik server — tidak dipanggil di alur gameplay manapun yang saya temukan (kemungkinan sisa kode lama/tidak terpakai) |
| `utils/UpdateChecker`, `utils/Metrics` | Update-check SpigotMC & analytics bStats — murni infrastruktur, bukan gameplay |

---

## 3. Alur Status "Down → Revive" (Inti Mekanisme)

Ini adalah bagian paling penting untuk direplikasi 1:1. Urutannya:

### 3.1 Masuk kondisi "down"
Dipicu di `EntityDamageEvent` (prioritas MONITOR): jika damage final ≥ HP pemain saat ini
**dan** penyebabnya bukan `VOID` **dan** pemain belum berstatus down:
- Jika `totem-first: true` di config **dan** pemain sedang memegang Totem of Undying
  (tangan utama atau offhand) → totem asli tetap jalan seperti biasa (tidak masuk status down).
- Selain itu (default) → damage di-nol-kan, HP dipaksa ke `0.1`, pemain masuk daftar
  "down". Pesan `shotDown` dikirim ke korban, dan ke penyerang juga kalau penyebabnya
  pukulan pemain lain.

### 3.2 Efek selama berstatus "down"
- `walkSpeed` diturunkan ke nilai config (`playersConfig.speed`, default `0.04`) — efek merayap pelan.
- Gamemode dipaksa `ADVENTURE` sementara (mencegah break/place block), gamemode asli disimpan untuk dikembalikan nanti.
- Pemain dilepas dari kendaraan apa pun yang sedang dinaiki.
- Sebuah blok `BARRIER` di-render **client-side saja** satu blok di atas kepala pemain yang sedang bergerak, supaya dia tidak bisa berdiri/lompat — dan disinkronkan ulang tiap kali dia berpindah blok.
- **Pose visual "merayap/roboh"**: pemain lain di sekitar (radius 100 blok, bukan via efek vanilla biasa) melihat tubuh korban dipaksa ke pose "berenang" (swimming pose) lewat packet metadata entity level-rendah, dikirim ulang **setiap tick** oleh scheduler. Ini **bukan** hasil dari `Player#setSwimming()` publik Bukkit saja — ada pemanggilan `setSwimming(true)`/`setSprinting(true)` publik, **plus** paket reflection manual khusus per versi NMS yang tampaknya memang dibutuhkan supaya pose-nya terlihat konsisten ke pemain lain.
- Regenerasi HP alami (`EntityRegainHealthEvent`) dibatalkan total.
- Tidak bisa: sprint, swim toggle manual, glide (elytra langsung dipaksa `false`), naik kendaraan/mob, interact block, tembak busur/trisula/panah, membuka inventorinya sendiri lewat klik normal, menjalankan command yang ada di `commands-blacklist` (default isinya perintah-perintah home/teleport dari plugin semacam Essentials — tujuannya mencegah korban "kabur" lewat teleport saat down).
- Mob berhenti nge-target pemain yang sedang down (`EntityTargetEvent` dibatalkan).
- HUD: scoreboard sidebar (judul, status, progress bar ASCII `█`, timer kematian, timer invulnerability) dan/atau title/subtitle — keduanya independen lewat `info.scoreboard` / `info.title`. `info.chat` ada di config tapi **ditandai eksplisit "(not implemented)" oleh pembuat aslinya** — fitur ini memang belum pernah dikerjakan di versi 0.4.4.

### 3.3 Dua timer paralel (dijalankan oleh 1 scheduler yang tick tiap detik)
- **Death timer** (`delays.deathDelay`, default 90 detik): kalau mencapai 0 sebelum sempat di-revive → `forceDeath` dipanggil.
- **Invulnerability timer** (`delays.invulnerabilityDelay`, default 30 detik, dimulai bareng saat down): selama timer ini jalan, damage masuk **dibatalkan total** kecuali lewat jalur `forceDeath` resmi. Setelah habis, status jadi "Vulnerable" di scoreboard — artinya pemain down yang sudah lewat fase invulnerable **bisa mati lagi kalau diserang**, bukan cuma dari timer habis.

### 3.4 Interaksi revive (yang me-revive)
Trigger-nya **bukan** klik kanan atau GUI, melainkan **sneak (shift) toggle** saat berada
dalam radius ≤ 1.0 blok dari pemain yang down:
- Pemain penolong **berdiri (tidak sneak)** dan ada korban down dalam jarak ≤1 blok →
  proses revive otomatis mulai (hanya kalau korban belum sedang direvive orang lain).
  Kalau `permissions.revivePlayerEnablePermission` aktif, butuh permission `ReviveMe.reliving`.
- Pemain penolong **sneak** saat sedang dalam proses me-revive seseorang → proses revive
  **dibatalkan**.
- Selama proses revive berjalan, **setiap tick pergerakan** kedua pemain dicek: kalau beda
  world atau jarak ≥ 1.0 blok → revive otomatis batal (silent, hanya kirim pesan `cancelReliving`).
- Progress: tiap detik — 1 particle `HEART` muncul di lokasi korban, 1 note-block sound
  "tick" (`playNote`, nada acak) ke kedua pemain, progress bar ASCII di scoreboard/title
  bertambah. Durasi total dari `relivingTime` (default **10 detik**, bukan 10 "hitungan" lain).
- **Jarak revive (≤1 blok) ini hardcoded di source, tidak ada opsi config untuk mengubahnya.**

### 3.5 Berhasil direvive
HP dikembalikan ke `relivedHealth` (default `0.5`) **kecuali** korban sempat terselamatkan
totem asli di jalur `forceDeath` (lihat 3.6) — dalam kasus itu HP tidak disentuh lagi
karena totem sudah mengatur HP-nya sendiri. Gamemode, walk speed, dan scoreboard
dikembalikan ke semula. Semua inventory viewer yang sempat membuka inventori korban
(lihat fitur item-steal, bagian 3.7) otomatis ditutup.

### 3.6 Gagal / dipaksa mati (`forceDeath`)
Dipicu oleh 3 hal: (a) death timer habis, (b) `EnableForceDeath: true` **dan** korban
berhenti sneak sambil masih down (artinya: korban "berdiri" dianggap menyerah), (c) korban
disconnect saat masih down. Alur: damage terakhir yang tersimpan diputar ulang dengan
nilai lethal (20.0). **Totem of Undying asli di tangan korban tetap dihormati** di jalur
ini — kalau ada totem, dia benar-benar diselamatkan oleh totem vanilla (bukan masuk down
lagi, status down langsung diakhiri dengan HP hasil totem). Kalau tidak ada totem, HP
dipaksa 0 → kematian normal + death screen vanilla.

### 3.7 Fitur item-steal (opsional, default mati)
Kalau `itemSteal: true`: klik kanan pada pemain yang sedang down (dan invulnerability-nya
sudah habis) akan membuka inventori korban untuk dijarah, dengan dua permission granular
opsional (`permissions.itemStealPlayer` untuk si penjarah, `permissions.itemStealVictim`
untuk apakah korban "boleh" dijarah).

### 3.8 Edge case yang memang ditangani eksplisit di source
- Pindah/teleport ke world yang masuk `disableWorlds` saat down → status down langsung
  diakhiri paksa.
- Disconnect saat down → `forceDeath` langsung dipanggil (state down tidak pernah
  "menggantung" menunggu reconnect), dan proses revive pihak lain yang sedang
  mem-bantu-nya otomatis dibatalkan juga.
- `onDisable` (reload/restart plugin) → **semua** pemain yang masih down langsung
  di-revive paksa (`reliveAll`), tidak dibiarkan nyangkut.
- Walk-speed lama pemain disimpan ke file cache YAML terpisah
  (`antiCrashBugs_Cache.yml`) khusus supaya kalau **server crash** saat pemain down,
  walk speed aslinya tetap bisa dikembalikan saat pemain itu join lagi — meskipun
  status "down"-nya sendiri tidak didesain untuk bertahan lintas-restart.

---

## 4. Command & Permission

| Command | Syntax | Permission | Keterangan |
|---|---|---|---|
| `/reviveme help` | — | — | Menampilkan bantuan + versi plugin |
| `/reviveme revive <player>` | wajib target online & sedang down | `ReviveMe.revive.others` | Paksa akhiri status down target (revive instan) |
| `/reviveme down <player>` | wajib target online & belum down | `ReviveMe.down.others` | Paksa masukkan target ke status down |
| `/reviveme reload` | — | `ReviveMe.reload` | Reload `config.yml` |
| `/reviveme debug` | hanya pemain | `ReviveMe.debug` | Toggle mode debug (broadcast log internal ke pengirim) |
| `/reviveme mdisable` | — | *(tanpa cek permission)* | Mematikan pesan iklan "versi premium" yang muncul 10 detik setelah OP join |
| Alias command | `/re` | — | Sama persis dengan `/reviveme` |

Permission tambahan yang dicek di tempat lain (semuanya **opt-in**, lewat toggle boolean
di config — defaultnya semua `false`, artinya secara default permission ini **tidak**
diberlakukan sama sekali):

| Permission | Diaktifkan oleh config | Fungsi |
|---|---|---|
| `ReviveMe.reliving` | `permissions.revivePlayerEnablePermission` | Syarat agar seseorang ditawarkan jadi "penolong" (muncul sebagai target sneak) |
| `ReviveMe.shotdown` | `permissions.reviveVictimEnablePermission` | Syarat agar seseorang bisa masuk status down sama sekali |
| `ReviveMe.ItemStealPlayer` | `permissions.itemStealPlayer` | Syarat boleh membuka inventori korban |
| `ReviveMe.ItemStealVictim` | `permissions.itemStealVictim` | Syarat korban "boleh" dijarah |

> Catatan: `plugin.yml` tidak mendeklarasikan satupun permission node di atas pada
> section `permissions:`. Artinya di server asli, semua node ini mengandalkan default
> Bukkit (OP = otomatis punya semua; non-OP harus di-grant manual lewat plugin
> permission seperti LuckPerms kalau fitur opt-in-nya diaktifkan).

---

## 5. Inventaris Lengkap `config.yml` (skema & default asli)

| Key | Default | Fungsi |
|---|---|---|
| `potion.enable` | `false` | Opsional: berikan potion effect permanen selama down |
| `potion.effect` | `BLINDNESS` | Jenis效ect-nya |
| `potion.level` | `1` | Amplifier efek |
| `totem-first` | `false` | Kalau `true`, totem asli di tangan lebih diprioritaskan daripada masuk status down |
| `EnableForceDeath` | `true` | Berdiri (stop sneak) saat down = dianggap menyerah → force death |
| `relivedHealth` | `0.5` | HP setelah berhasil direvive |
| `relivingTime` | `10` | Lama proses revive (detik) |
| `itemSteal` | `false` | Aktifkan fitur jarah inventori korban |
| `disbleWorldsEnable` *(typo asli)* | `true` | Aktifkan daftar world yang di-skip |
| `enableWorldsEnable` | `false` | Aktifkan mode whitelist world (kebalikan dari disable) |
| `disableWorlds` | `[world1, world2, world3]` | Daftar world yang di-skip dari mekanisme |
| `enableWorlds` | `[world1, world2, world3]` | Daftar world yang **hanya** itu saja yang aktif |
| `delays.deathDelay` | `90` | Detik sebelum force death kalau belum direvive |
| `delays.invulnerabilityDelay` | `30` | Detik invulnerable setelah masuk status down |
| `info.scoreboard` | `true` | Tampilkan HUD scoreboard |
| `info.title` | `false` | Tampilkan HUD title/subtitle |
| `info.chat` | `false (not implemented)` | **Belum pernah diimplementasikan di source** |
| `title.title` / `title.subTitle` | lihat jar | Template title, placeholder `<STATUS>` `<BAR>` `<DEATHTIME>` `<INVULNERABILITY>` |
| `scoreboard.*` (7 key) | lihat jar | Semua teks baris scoreboard + placeholder `<TIME>` |
| `playersConfig.speed` | `0.04` | Walk speed saat down |
| `messages.*` (9 kelompok pesan) | lihat jar | Semua teks pesan chat, placeholder `<VICTIM>`/`<PLAYER>`/`<PERMISSION>` |
| `permissions.*` (4 toggle) | semua `false` | Lihat tabel permission di atas |
| `sounds.reliving` | `1` | Index nada `playNote` (1–9, bukan `Sound` enum) |
| `sounds.noPermission` | `ENTITY_VILLAGER_NO` | Nama enum `Sound` |
| `sounds.revivedSuccessfully` | `ENTITY_MAGMA_CUBE_JUMP` | Nama enum `Sound` |
| `CitizensCompatibility.enable` / `.damagedNpc` | `false` / `false` | Soft-depend Citizens |
| `CrackShotCompatibility.enable` / `.useWeaponIfDamaged` | `false` / `false` | Soft-depend CrackShot |
| `QualityArmoryCompatibility.enable` / `.useWeaponIfDamaged` | `false` / `false` | Soft-depend QualityArmory |
| `commands-blacklist` | 27 entri (home/tp Essentials dkk) | Command yang diblok saat down |

---

## 6. `ReviveMeApi` (untuk integrasi plugin/Skript lain)

4 kemampuan statis yang diekspos: paksa-down satu pemain, paksa-revive satu pemain,
revive semua pemain yang sedang down, dan query status (apakah sedang direvive / sedang
down + sisa waktu down). Tidak ada event custom (`Event`/`Cancellable`) yang dipublikasikan
— integrasi sepenuhnya lewat pemanggilan method langsung, bukan listening event.

---

## 7. Hal yang SAYA TEMUKAN TIDAK ADA di plugin asli (penting — jangan dianggap ada)

Sesuai instruksi untuk tidak mengarang fitur, berikut bagian yang eksplisit
**tidak ditemukan** di source v0.4.4 ini meski ada di brief sebagai "hal yang wajib
diperiksa":

- **Tidak ada sistem cooldown setelah revive berhasil.** Yang ada hanya
  invulnerability window (poin 3.3) yang mulai **saat masuk status down**, bukan
  cooldown terpisah setelah berhasil direvive. Kalau Anda menginginkan cooldown
  tambahan (mis. "tidak bisa direvive 2x dalam 60 detik"), itu akan jadi **fitur baru**
  di luar replikasi 1:1 — saya tidak akan menambahkannya diam-diam, perlu konfirmasi
  Anda dulu (lihat bagian keputusan di bawah).
- **Tidak ada config untuk jarak revive** — hardcoded `≤ 1.0` blok di source.
- **Tidak ada GUI inventory** sama sekali untuk proses revive (full scoreboard/title/
  actionbar/sound/particle based).
- **Tidak ada penyimpanan data pemain persisten** (statistik, riwayat revive, dll) —
  hanya satu file cache kecil untuk walk-speed sebagai antisipasi crash.
- **Tidak ada integrasi WorldGuard**, economy, atau database apa pun.
- `info.chat` ditandai eksplisit "not implemented" oleh pembuat aslinya sendiri.

---

## 8. Akar Masalah Ketidakcocokan dengan Minecraft 1.21.1

Berdasarkan struktur kode (bukan hasil uji langsung di server 1.21.1 — lihat batasan di
bagian 9), ada 3 lapis masalah yang saling bertumpuk:

1. **Tidak ada implementasi versi untuk 1.18.2 ke atas sama sekali** (folder versi
   berhenti di `v1_18_R1`). Jadi fitur pose "merayap/roboh" (lewat `ISendPlay`) dan
   action-bar berdurasi (lewat `IActionBarUtil`) akan gagal dipilih saat startup —
   dan karena pemanggilan `Class.forName` dibungkus `catch(Exception e){}` **tanpa
   log apa pun**, kegagalan ini **senyap total**: server tidak akan menunjukkan error,
   tapi dua fitur visual itu akan non-aktif begitu saja.
2. Bahkan seandainya ada folder `v1_21_R1`, kelas-kelas versi lama di dalam jar ini
   memanggil method internal NMS dengan nama hasil obfuskasi lama (nama 1–2 huruf
   seperti `a`, `b`, `ai`) dari mapping CraftBukkit sebelum era Mojang-mapping
   (sebelum 1.17 akhir/1.18 awal). Mapping itu sudah berubah total di versi modern,
   jadi pendekatan reflection-nya tidak bisa dipakai ulang mentah-mentah untuk 1.21.1
   — perlu ditulis ulang dari nol terhadap internal server yang sekarang.
3. `plugin.yml` mendeklarasikan `api-version: 1.14`, dan ada beberapa pola pemanggilan
   API lama di source (akses item di tangan gaya lama, `sendBlockChange` dengan
   parameter byte data mentah) yang sudah **deprecated** cukup lama di Paper — saya
   **tidak bisa memastikan dari pembacaan kode saja** apakah ini akan membuat plugin
   gagal total saat `onEnable` di 1.21.1 (crash keras) atau cuma berjalan dengan
   sebagian fitur visual mati (degradasi senyap seperti poin 1). Ini satu-satunya
   bagian analisis yang idealnya dikonfirmasi dengan uji-muat jar asli ini di server
   test Paper 1.21.1 kosong — kalau Anda punya server test, log error pertama saat
   `/reload` atau start akan langsung menjelaskan mana yang benar.

---

## 9. Batasan Analisis Ini (transparansi, sesuai instruksi Anda)

- Analisis ini murni dari pembacaan source statis, bukan dari menjalankan plugin asli
  di server sungguhan. Saya tidak menebak perilaku apa pun yang tidak terlihat jelas
  di source; bagian yang saya tidak yakin (poin 3 di atas) saya tandai eksplisit sebagai
  belum terkonfirmasi, bukan dianggap pasti.
- Saya belum membaca isi `utils/Spigboard.java`, `utils/SpigboardEntry.java`, dan
  `utils/Metrics.java` baris-per-baris karena ketiganya adalah utilitas generik
  (wrapper scoreboard & bStats analytics) yang tidak mempengaruhi aturan gameplay —
  kalau Anda ingin saya tetap telusuri detailnya, saya bisa lakukan di langkah
  berikutnya.
- `config.yml` yang dianalisis adalah **default bawaan jar**, bukan config yang
  sedang aktif di server Anda. Kalau config di server Anda sudah pernah diubah dari
  default (banyak server melakukan ini), replika perlu dicocokkan ke config Anda yang
  sekarang, bukan ke default jar ini. Tolong kirimkan `config.yml` aktif di server
  Anda kalau berbeda, supaya migrasi benar-benar 1:1 ke pengalaman yang pemain Anda
  sudah terbiasa, bukan ke factory default.

---

## 10. Tabel Checklist Parity (fitur asli → status rencana implementasi baru)

| # | Fitur asli | Rencana di replika 1.21.1 |
|---|---|---|
| 1 | Trigger down saat damage lethal, cek totem-first | Direplikasi identik |
| 2 | Barrier block client-side di atas kepala | Direplikasi identik (API publik, tidak perlu NMS) |
| 3 | Pose "merayap" via packet NMS per versi | **Perlu keputusan desain** — lihat bagian 11 |
| 4 | Death timer & invulnerability timer | Direplikasi identik |
| 5 | Revive via sneak-toggle + radius 1 blok | Direplikasi identik |
| 6 | Progress bar ASCII, particle, note sound | Direplikasi identik (texts dipindah ke Adventure Component) |
| 7 | Force death + hormati totem asli | Direplikasi identik |
| 8 | Blokir command (blacklist), sprint, bow, glide, dll | Direplikasi identik |
| 9 | Item-steal opsional + 2 permission | Direplikasi identik |
| 10 | Soft-depend Citizens/CrackShot/QualityArmory | Direplikasi identik (soft-depend, tidak wajib) |
| 11 | `ReviveMeApi` statis | Direplikasi identik, nama method dipertahankan untuk kompatibilitas script lama |
| 12 | Command `/reviveme` + alias `/re`, semua sub-command & permission | Direplikasi identik |
| 13 | Seluruh key `config.yml` & default value | Direplikasi identik |
| 14 | Scoreboard sidebar 16+ karakter via team-prefix hack | **Diganti** teknik lama ini dengan API scoreboard modern Paper (Adventure Component, tanpa batas 16 karakter) — hasil akhir terlihat sama, caranya lebih bersih |
| 15 | Update-checker SpigotMC + iklan "versi premium" 10 detik setelah OP join | **Perlu keputusan** — lihat bagian 11 |
| 16 | `utils/Utils.getIp()` (lookup IP publik) | Tidak dipakai di alur gameplay manapun yang saya temukan → **diusulkan tidak diikutkan** kecuali Anda tahu ada pemakaian lain |
| 17 | Cooldown setelah revive berhasil | **Tidak ada di asli** — opsional ditambahkan sebagai fitur baru, perlu persetujuan Anda |
| 18 | Config jarak revive | **Tidak ada di asli** (hardcoded 1 blok) — opsional dijadikan configurable sebagai fitur baru |

---

## 11. Keputusan Desain yang Perlu Konfirmasi Anda Sebelum Coding Dimulai

Saya tidak akan mulai menulis source code implementasi sebelum 3 hal ini jelas,
supaya tidak salah arah dan harus menulis ulang besar-besaran nanti.
