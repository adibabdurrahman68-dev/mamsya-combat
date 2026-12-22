# Deployment Guide — MAMSYA COMBAT: ULTIMATE SHOWDOWN

## 1. Backend Multiplayer Server (Google Cloud Run)

Folder `multiplayer-server/` berisi server WebSocket authoritative (Node.js >= 20, tanpa dependency eksternal).

### Environment Variables Wajib di Produksi
Jangan pernah hardcode secret/key ke dalam source code atau Dockerfile. Set lewat Cloud Run environment variables / Secret Manager:

- `PORT=8080` (diatur otomatis oleh Cloud Run)
- `ALLOWED_ORIGINS=https://ais-dev-dkbkifqxmcjkdtgq5u3jva-413866702958.asia-southeast1.run.app,https://ais-pre-dkbkifqxmcjkdtgq5u3jva-413866702958.asia-southeast1.run.app`
- `VERIFY_FIREBASE_TOKENS=true`
- `FIREBASE_WEB_API_KEY=<dari Secret Manager / Firebase Console Project Settings>`

> Catatan: Klien native Android (OkHttp WebSocket) tidak mengirim header `Origin`, sehingga tetap diizinkan. Klien browser/web preview akan divalidasi ketat terhadap `ALLOWED_ORIGINS`.

### Deploy ke Cloud Run
Jalankan dari dalam folder `multiplayer-server/`:

```bash
gcloud run deploy mamsya-combat-ws \
  --source . \
  --region asia-southeast1 \
  --allow-unauthenticated \
  --port 8080 \
  --session-affinity \
  --min-instances 1 \
  --max-instances 1 \
  --timeout 3600 \
  --set-env-vars "ALLOWED_ORIGINS=https://ais-dev-dkbkifqxmcjkdtgq5u3jva-413866702958.asia-southeast1.run.app,https://ais-pre-dkbkifqxmcjkdtgq5u3jva-413866702958.asia-southeast1.run.app,VERIFY_FIREBASE_TOKENS=true" \
  --set-secrets "FIREBASE_WEB_API_KEY=FIREBASE_WEB_API_KEY:latest"
```

> Catatan arsitektur penting: `--max-instances 1` wajib selama state room masih disimpan di memori proses. Untuk multi-instance scaling di masa depan, tambahkan Redis pub/sub / sticky room router.

### Verifikasi Endpoint Health
Setelah deploy selesai, cek:

```bash
curl https://<URL-CLOUD-RUN>/health
```

Pastikan JSON mengembalikan:
- `"status": "ok"`
- `"originAllowListActive": true`
- `"firebaseTokenVerification": true`

## 2. Frontend Android Client

1. Publish aplikasi Android / AI Studio Preview melalui panel **Publish**.
2. Di dalam aplikasi, buka **Settings → Match Server URL** (atau layar **Online Multiplayer**).
3. Masukkan URL Cloud Run dalam format `wss://<URL-CLOUD-RUN>` (bukan `ws://` untuk produksi karena `network_security_config.xml` memblokir cleartext di luar `localhost`/`10.0.2.2`).
4. Pastikan SHA-1 / SHA-256 fingerprint APK/AAB terdaftar di Firebase Console agar Google Sign-In (`CredentialManager`) berjalan pada build rilis.

## 3. Checklist QA Wajib Sebelum Rilis Produksi

Game **belum siap produksi** sebelum semua poin berikut berhasil pada perangkat fisik nyata:

- [ ] Deploy server WebSocket ke Cloud Run & verifikasi `/health` (`wss://` aktif).
- [ ] Uji 2 perangkat fisik pada **2 jaringan berbeda** (mis. Wi-Fi dan 4G/5G seluler).
- [ ] Login Google Sign-In di kedua perangkat dengan 2 akun berbeda.
- [ ] Player 1 `Create Room`, Player 2 `Join Room` memakai Room Code.
- [ ] Verifikasi perubahan karakter & status `Ready` tersinkronisasi real-time.
- [ ] Verifikasi countdown 3..2..1 mulai serentak dan battle sync mulus (cek indikator `ms` ping).
- [ ] Matikan jaringan salah satu HP selama 5–10 detik, lalu nyalakan lagi untuk menguji `reconnectToken`.
- [ ] Selesaikan pertandingan sampai `Victory Screen` & uji `Rematch` + `Leave Room`.
- [ ] Uji minimal 2 room aktif secara bersamaan (4 perangkat) tanpa state bocor antar room.
