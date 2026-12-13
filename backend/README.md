# Ojantha Nexus — Private GitHub License & Force-Update Backend

This backend securely proxies **`rkantitalukder-glitch/-ojantha-nexus-license`** (`main` branch) without ever shipping a GitHub Personal Access Token (PAT) inside the Android APK.

## 1. Private GitHub Repository Files
In your private repo `rkantitalukder-glitch/-ojantha-nexus-license` (`main` branch):

### `Userkey.txt`
One permanent Device HWID per line (exact match, e.g.):
```text
NX-7A4C-9281-BD2F-60E1
NX-91E2-4B08-AA11-3F90
```

### `Update.json`
When `updateEnabled` is `true`, all app instances immediately lock onto the unskippable Force Update screen. Delete `Update.json` or set `"updateEnabled": false` to unlock.
```json
{
  "updateEnabled": true,
  "version": "2.0",
  "title": "Critical Update Required",
  "message": "Please join our Telegram channel and install the latest build.",
  "telegramChannelUrl": "https://t.me/rsmarketin",
  "forceJoinTelegram": true,
  "updatedAt": "2026-12-13T00:00:00Z"
}
```

## 2. Create Fine-Grained GitHub PAT
1. GitHub Settings → Developer settings → Personal access tokens → **Fine-grained tokens**.
2. Repository access: **Only select repositories** → `rkantitalukder-glitch/-ojantha-nexus-license`.
3. Permissions: **Contents → Read-only**.
4. Copy the token (`GITHUB_PAT`).

## 3. Deploy Backend (Render / Railway / Fly.io / VPS)
```bash
cd backend
npm install
PORT=8080 GITHUB_PAT="your_pat" APP_CLIENT_TOKEN="your_secret_token" npm start
```
Set environment variables on your hosting provider:
- `GITHUB_PAT` = your fine-grained PAT
- `APP_CLIENT_TOKEN` = random secret string
- `ALLOWED_CERT_SHA256` = comma-separated uppercase SHA-256 of your APK signing keystore(s)

## 4. Connect Android App (AI Studio Secrets / `.env`)
Set these in the **Secrets** panel in AI Studio (or root `.env`, never commit `.env`):
```properties
LICENSE_BACKEND_URL=https://your-deployed-backend.example.com
LICENSE_APP_TOKEN=your_secret_token
EXPECTED_CERT_SHA256=YOUR_RELEASE_KEYSTORE_SHA256_OPTIONAL
```
