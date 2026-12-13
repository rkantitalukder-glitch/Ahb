'use strict';

const crypto = require('crypto');
const express = require('express');

const app = express();
app.disable('x-powered-by');
app.use(express.json({ limit: '16kb' }));

// Strictly locked to the authorized private repository only
const GITHUB_OWNER = 'rkantitalukder-glitch';
const GITHUB_REPO = '-ojantha-nexus-license';
const GITHUB_BRANCH = 'main';
const DEFAULT_TELEGRAM_URL = 'https://t.me/rsmarketin';

const PORT = Number(process.env.PORT || 8080);
const GITHUB_PAT = (process.env.GITHUB_PAT || '').trim();
const APP_CLIENT_TOKEN = (process.env.APP_CLIENT_TOKEN || '').trim();
const ALLOWED_CERTS = (process.env.ALLOWED_CERT_SHA256 || '')
  .split(',')
  .map((s) => s.replace(/:/g, '').trim().toUpperCase())
  .filter(Boolean);

// Lightweight in-memory rate limit (60 req/min per IP)
const rateMap = new Map();
function rateLimit(req, res, next) {
  const ip = req.headers['x-forwarded-for']?.split(',')[0]?.trim() || req.socket.remoteAddress || 'unknown';
  const now = Date.now();
  const entry = rateMap.get(ip);
  if (!entry || now > entry.resetAt) {
    rateMap.set(ip, { count: 1, resetAt: now + 60_000 });
    return next();
  }
  entry.count += 1;
  if (entry.count > 60) {
    return res.status(429).json({
      ok: false,
      status: 'LOCKED',
      approved: false,
      message: 'Too many verification requests. Please wait 1 minute.'
    });
  }
  return next();
}

function timingSafeMatch(provided, expected) {
  const a = Buffer.from(String(provided || ''), 'utf8');
  const b = Buffer.from(String(expected || ''), 'utf8');
  if (a.length !== b.length || a.length === 0) return false;
  return crypto.timingSafeEqual(a, b);
}

async function fetchPrivateRepoFile(filePath) {
  if (!GITHUB_PAT) {
    const err = new Error('GITHUB_PAT is not configured on backend server');
    err.statusCode = 503;
    throw err;
  }

  const url = `https://api.github.com/repos/${GITHUB_OWNER}/${GITHUB_REPO}/contents/${filePath}?ref=${GITHUB_BRANCH}`;
  const response = await fetch(url, {
    method: 'GET',
    headers: {
      Authorization: `Bearer ${GITHUB_PAT}`,
      Accept: 'application/vnd.github.v3+json',
      'User-Agent': 'Ojantha-Nexus-Gate/1.0',
      'X-GitHub-Api-Version': '2022-11-28',
      'Cache-Control': 'no-cache'
    }
  });

  if (response.status === 404) {
    return { exists: false, text: '' };
  }

  if (response.status === 401 || response.status === 403) {
    const err = new Error(`GitHub authentication rejected (HTTP ${response.status})`);
    err.statusCode = 502;
    throw err;
  }

  if (!response.ok) {
    const err = new Error(`GitHub upstream failure (HTTP ${response.status})`);
    err.statusCode = 502;
    throw err;
  }

  const payload = await response.json();
  if (!payload || typeof payload.content !== 'string') {
    const err = new Error('Malformed GitHub Contents API response');
    err.statusCode = 502;
    throw err;
  }

  const cleanB64 = payload.content.replace(/[\r\n\s]/g, '');
  const decodedText = Buffer.from(cleanB64, 'base64').toString('utf8');
  return { exists: true, text: decodedText };
}

app.get('/api/v1/gate/health', (_req, res) => {
  res.json({
    ok: true,
    configured: Boolean(GITHUB_PAT),
    repo: `${GITHUB_OWNER}/${GITHUB_REPO}`
  });
});

app.post('/api/v1/gate/verify', rateLimit, async (req, res) => {
  res.setHeader('Cache-Control', 'no-store');

  if (APP_CLIENT_TOKEN) {
    const clientKey = req.header('X-App-Client-Key') || '';
    if (!timingSafeMatch(clientKey, APP_CLIENT_TOKEN)) {
      return res.status(401).json({
        ok: false,
        status: 'LOCKED',
        approved: false,
        message: 'Unauthorized client token.'
      });
    }
  }

  const hwid = String(req.body?.hwid || '').trim();
  const certSha256 = String(req.body?.certSha256 || '').replace(/:/g, '').trim().toUpperCase();

  if (!/^[A-Za-z0-9_-]{8,64}$/.test(hwid)) {
    return res.status(400).json({
      ok: false,
      status: 'LOCKED',
      approved: false,
      message: 'Invalid Device HWID format.'
    });
  }

  if (ALLOWED_CERTS.length > 0 && !ALLOWED_CERTS.includes(certSha256)) {
    return res.status(403).json({
      ok: false,
      status: 'LOCKED',
      approved: false,
      message: 'Unrecognized APK signing fingerprint.'
    });
  }

  try {
    // 1. Check Update.json first (Force Update Gate)
    const updateFile = await fetchPrivateRepoFile('Update.json');
    if (updateFile.exists) {
      let parsedUpdate;
      try {
        parsedUpdate = JSON.parse(updateFile.text);
      } catch {
        return res.status(502).json({
          ok: false,
          status: 'LOCKED',
          approved: false,
          message: 'Invalid Update.json manifest on server.'
        });
      }

      if (parsedUpdate && parsedUpdate.updateEnabled === true) {
        return res.status(200).json({
          ok: true,
          status: 'FORCE_UPDATE',
          approved: false,
          updateEnabled: true,
          update: {
            updateEnabled: true,
            version: String(parsedUpdate.version || '2.0'),
            title: String(parsedUpdate.title || 'Required Update Available'),
            message: String(
              parsedUpdate.message || 'Please update to the latest version via our Telegram channel.'
            ),
            telegramChannelUrl: String(parsedUpdate.telegramChannelUrl || DEFAULT_TELEGRAM_URL).trim() || DEFAULT_TELEGRAM_URL,
            forceJoinTelegram: parsedUpdate.forceJoinTelegram !== false,
            updatedAt: String(parsedUpdate.updatedAt || '')
          }
        });
      }
    }

    // 2. Check Userkey.txt line-by-line for exact HWID match
    const userkeyFile = await fetchPrivateRepoFile('Userkey.txt');
    if (!userkeyFile.exists) {
      return res.status(502).json({
        ok: false,
        status: 'LOCKED',
        approved: false,
        message: 'License registry file unavailable on server.'
      });
    }

    const normalizedHwid = hwid.toUpperCase();
    const approvedList = userkeyFile.text
      .split(/\r?\n/)
      .map((line) => line.split('#')[0].trim().toUpperCase())
      .filter(Boolean);

    if (approvedList.includes(normalizedHwid)) {
      return res.status(200).json({
        ok: true,
        status: 'APPROVED',
        approved: true,
        updateEnabled: false
      });
    }

    return res.status(200).json({
      ok: true,
      status: 'LOCKED',
      approved: false,
      updateEnabled: false,
      message: 'Device not authorized. Send your Device ID to Admin for approval.'
    });
  } catch (err) {
    const code = err.statusCode || 502;
    return res.status(code).json({
      ok: false,
      status: 'LOCKED',
      approved: false,
      message: err.message || 'License verification error.'
    });
  }
});

app.listen(PORT, () => {
  console.log(`Ojantha Nexus gate server listening on port ${PORT}`);
});
