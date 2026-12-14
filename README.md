# JefzArab
Belajar nahwu, shorof, dan i'lal dari dasar sampai lanjut. Dua mode: Normal (seperti buku) dan Animasi (suara + teks bergerak).

## Rilis APK
1. Buat repository GitHub, upload semua isi folder ini ke branch `main`.
2. Tab **Actions** akan otomatis membangun APK. Hasilnya di tab **Releases**.
3. (Opsional, agar APK bisa di-update tanpa uninstall) isi Secrets: `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`.

## Menambah isi
Daftar kitab ada di `app/src/main/assets/books.json`. Isi tiap kitab ada di `app/src/main/assets/books/<id>.json`.
Setiap step punya: `text` (wajib), `ar`, `tree` (bagan pohon), `table`, `dalil`, `note`.
