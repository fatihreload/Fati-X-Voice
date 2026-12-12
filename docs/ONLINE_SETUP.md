# Mengaktifkan mode Online (Google Cloud Text-to-Speech)

1. Buka https://console.cloud.google.com dan buat/pilih sebuah **Project**.
2. **Billing:** Cloud TTS biasanya mewajibkan akun penagihan aktif, walaupun ada kuota gratis bulanan. Periksa kuota dan harga terbaru di halaman harga Cloud Text-to-Speech, dan pasang **budget alert** agar tidak ada tagihan tak terduga.
3. Menu **APIs & Services > Library**, cari **Cloud Text-to-Speech API**, klik **Enable**.
4. Menu **APIs & Services > Credentials > Create credentials > API key**.
5. Klik **Restrict key** dan di *API restrictions* pilih hanya **Cloud Text-to-Speech API**. Simpan.
6. Di aplikasi: **Pengaturan > Layanan online > API Key**, tempel kunci tadi.
7. Pilih mode **Online**, bahasa Indonesia, suara Ayu/Bagas/Candra/Dewi, lalu tekan **Ubah Menjadi Suara**.

Pesan error umum:
- *403 / API Key tidak valid*: API belum di-Enable, billing belum aktif, atau kunci salah.
- *429*: kuota habis. Gunakan mode Offline atau tunggu reset kuota.
- *400*: nama suara tidak tersedia untuk akun Anda. Pilih suara lain.

Keamanan: kunci tersimpan hanya di HP Anda. Kunci yang dibatasi ke satu API dan dipasang budget alert aman untuk pemakaian pribadi.
Jika aplikasi dibagikan ke orang lain, gunakan **proxy** (lihat README) supaya kunci tidak berada di HP pengguna.
