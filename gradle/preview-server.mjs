import http from 'node:http';
import fs from 'node:fs';
import path from 'node:path';

const rootDir = process.argv[2] || process.cwd();
const port = Number(process.env.PREVIEW_PORT || process.env.DEFAULT_APP_PORT || 3000);
const MAX_DIRECT_BYTES = 30 * 1024 * 1024; // Stay safely under Cloud Run's 32 MiB HTTP/1.1 response limit
const CHUNK_SIZE = 8 * 1024 * 1024; // 8 MiB per chunk

process.on('SIGHUP', () => {});

function findLatestApk() {
  const candidates = [
    path.join(rootDir, 'app', 'build', 'outputs', 'apk', 'debug', 'app-debug.apk'),
    path.join(rootDir, '.build-outputs', 'app-debug.apk'),
  ];
  let best = null;
  for (const filePath of candidates) {
    try {
      const stat = fs.statSync(filePath);
      if (stat.isFile() && stat.size > 0) {
        if (!best || stat.mtimeMs > best.mtimeMs) {
          best = { filePath, size: stat.size, mtimeMs: stat.mtimeMs };
        }
      }
    } catch {
      // Ignore missing candidates
    }
  }
  return best;
}

function sendJson(req, res, statusCode, payload) {
  const body = Buffer.from(JSON.stringify(payload), 'utf8');
  res.writeHead(statusCode, {
    'Content-Type': 'application/json; charset=utf-8',
    'Cache-Control': 'no-cache, no-store, must-revalidate',
    'Content-Length': body.length,
  });
  if (req.method === 'HEAD') {
    res.end();
  } else {
    res.end(body);
  }
}

function sendHtml(req, res, statusCode, html) {
  const body = Buffer.from(html, 'utf8');
  res.writeHead(statusCode, {
    'Content-Type': 'text/html; charset=utf-8',
    'Cache-Control': 'no-cache, no-store, must-revalidate',
    'Content-Length': body.length,
  });
  if (req.method === 'HEAD') {
    res.end();
  } else {
    res.end(body);
  }
}

function streamFileSlice(req, res, filePath, start, end, totalSize, statusCode, extraHeaders = {}) {
  const length = end - start + 1;
  const headers = {
    'Content-Type': 'application/octet-stream',
    'Accept-Ranges': 'bytes',
    'Content-Length': length,
    'Cache-Control': 'no-cache, no-store, must-revalidate',
    ...extraHeaders,
  };
  if (statusCode === 206) {
    headers['Content-Range'] = `bytes ${start}-${end}/${totalSize}`;
  }
  res.writeHead(statusCode, headers);
  if (req.method === 'HEAD') {
    res.end();
    return;
  }
  const stream = fs.createReadStream(filePath, { start, end });
  stream.on('error', () => {
    if (!res.headersSent) {
      res.writeHead(500, { 'Content-Type': 'text/plain; charset=utf-8' });
    }
    res.end();
  });
  res.on('close', () => {
    stream.destroy();
  });
  stream.pipe(res);
}

function renderPreviewPage(apk, autoDownload = false) {
  const apkReady = Boolean(apk);
  const apkStatus = apk
    ? `Ready (${(apk.size / (1024 * 1024)).toFixed(2)} MB)`
    : 'Building debug APK...';

  return `<!doctype html>
<html lang="en">
<head>
  <meta charset="utf-8"/>
  <meta name="viewport" content="width=device-width,initial-scale=1"/>
  <title>KhataWise</title>
  <style>
    :root{color-scheme:dark}
    body{margin:0;min-height:100vh;display:flex;align-items:center;justify-content:center;background:#0F1720;color:#E8EEF5;font-family:-apple-system,BlinkMacSystemFont,"Segoe UI",Roboto,sans-serif;padding:24px;box-sizing:border-box}
    .card{background:#1A2330;border:1px solid #2A3646;border-radius:18px;max-width:460px;width:100%;padding:28px;box-sizing:border-box}
    .badge{display:inline-flex;align-items:center;gap:8px;background:#12372B;color:#6EE7B7;font-size:12px;font-weight:700;padding:6px 12px;border-radius:8px;text-transform:uppercase}
    .dot{width:8px;height:8px;border-radius:50%;background:#34D399}
    h1{margin:16px 0 8px;font-size:22px;color:#E8EEF5}
    p{margin:0 0 18px;font-size:14px;line-height:1.55;color:#9AA8BA}
    .meta{background:#243040;border:1px solid #2A3646;border-radius:12px;padding:14px 16px;font-size:13px;color:#E8EEF5;margin-bottom:18px}
    .btn{display:inline-flex;align-items:center;justify-content:center;width:100%;box-sizing:border-box;background:#0B7A55;color:#FFF;border:0;cursor:pointer;text-decoration:none;font-weight:700;font-size:15px;padding:14px 20px;border-radius:12px;transition:opacity .15s}
    .btn:disabled{opacity:.65;cursor:not-allowed}
    .progress-wrap{display:none;margin-top:14px}
    .progress-bar{height:8px;border-radius:999px;background:#243040;overflow:hidden}
    .progress-fill{height:100%;width:0%;background:#34D399;transition:width .2s ease}
    .progress-label{margin-top:8px;font-size:12px;color:#9AA8BA;text-align:center}
  </style>
</head>
<body>
  <div class="card">
    <div class="badge"><span class="dot"></span> Android Build Active</div>
    <h1>KhataWise (in.khatawise.store)</h1>
    <p>Native Android Jetpack Compose application compiled with JDK 21 &amp; Android SDK 36.</p>
    <div class="meta"><strong>APK Status:</strong> <span id="apk-status">${apkStatus}</span></div>
    <button id="download-btn" class="btn" type="button" ${apkReady ? '' : 'disabled'}>Download Debug APK</button>
    <div id="progress-wrap" class="progress-wrap">
      <div class="progress-bar"><div id="progress-fill" class="progress-fill"></div></div>
      <div id="progress-label" class="progress-label">Preparing download...</div>
    </div>
  </div>
  <script>
    const btn = document.getElementById('download-btn');
    const wrap = document.getElementById('progress-wrap');
    const fill = document.getElementById('progress-fill');
    const label = document.getElementById('progress-label');
    let downloading = false;

    async function downloadApkChunked() {
      if (downloading) return;
      downloading = true;
      btn.disabled = true;
      btn.textContent = 'Downloading APK...';
      wrap.style.display = 'block';
      fill.style.width = '2%';
      label.textContent = 'Checking latest build...';

      try {
        const metaRes = await fetch('/apk-meta.json', { credentials: 'same-origin', cache: 'no-store' });
        if (!metaRes.ok) throw new Error('Could not read APK metadata (' + metaRes.status + ')');
        const meta = await metaRes.json();
        if (!meta.ready || !meta.size) throw new Error('APK is still building. Please try again in a moment.');

        const total = meta.size;
        const chunkSize = meta.chunkSize || ${CHUNK_SIZE};
        const parts = [];
        let received = 0;

        while (received < total) {
          const length = Math.min(chunkSize, total - received);
          const chunkRes = await fetch(
            '/KhataWise-debug.apk?offset=' + received + '&length=' + length,
            { credentials: 'same-origin', cache: 'no-store' }
          );
          if (!chunkRes.ok) {
            throw new Error('Chunk download failed (' + chunkRes.status + ')');
          }
          const buf = await chunkRes.arrayBuffer();
          if (buf.byteLength === 0) throw new Error('Unexpected empty chunk');
          parts.push(buf);
          received += buf.byteLength;
          const pct = Math.min(100, Math.round((received / total) * 100));
          fill.style.width = pct + '%';
          label.textContent = 'Downloading ' + (received / (1024 * 1024)).toFixed(1) + ' / ' + (total / (1024 * 1024)).toFixed(1) + ' MB (' + pct + '%)';
        }

        const blob = new Blob(parts, { type: 'application/vnd.android.package-archive' });
        const url = URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = url;
        a.download = meta.filename || 'KhataWise-debug.apk';
        document.body.appendChild(a);
        a.click();
        a.remove();
        setTimeout(() => URL.revokeObjectURL(url), 60000);
        label.textContent = 'Download complete (' + (total / (1024 * 1024)).toFixed(2) + ' MB)';
        btn.textContent = 'Download Debug APK';
      } catch (err) {
        label.textContent = err && err.message ? err.message : 'Download failed. Please retry.';
        btn.textContent = 'Retry Download';
      } finally {
        downloading = false;
        btn.disabled = false;
      }
    }

    btn.addEventListener('click', downloadApkChunked);
    ${autoDownload ? 'if (!btn.disabled) { downloadApkChunked(); }' : ''}
  </script>
</body>
</html>`;
}

const server = http.createServer((req, res) => {
  try {
    const parsedUrl = new URL(req.url || '/', 'http://localhost');
    const urlPath = parsedUrl.pathname;

    if (urlPath === '/favicon.ico') {
      res.writeHead(204, { 'Cache-Control': 'public, max-age=86400' });
      res.end();
      return;
    }

    if (urlPath === '/health') {
      sendJson(req, res, 200, { status: 'ok' });
      return;
    }

    const apk = findLatestApk();

    if (urlPath === '/apk-meta.json') {
      sendJson(req, res, 200, {
        ready: Boolean(apk),
        size: apk ? apk.size : 0,
        filename: 'KhataWise-debug.apk',
        chunkSize: CHUNK_SIZE,
      });
      return;
    }

    if (urlPath === '/KhataWise-debug.apk' || urlPath === '/app-debug.apk') {
      if (!apk) {
        const msg = 'APK not found';
        res.writeHead(404, { 'Content-Type': 'text/plain; charset=utf-8', 'Content-Length': Buffer.byteLength(msg) });
        res.end(req.method === 'HEAD' ? undefined : msg);
        return;
      }

      // 1. Explicit chunk query params (?offset=0&length=8388608) — stays safely below Cloud Run's 32 MiB limit
      const offsetParam = parsedUrl.searchParams.get('offset');
      if (offsetParam !== null) {
        const offset = Number.parseInt(offsetParam, 10);
        const requestedLength = Number.parseInt(parsedUrl.searchParams.get('length') || String(CHUNK_SIZE), 10);
        if (!Number.isFinite(offset) || offset < 0 || offset >= apk.size) {
          res.writeHead(416, { 'Content-Type': 'text/plain; charset=utf-8' });
          res.end('Invalid offset');
          return;
        }
        const safeLength = Math.max(1, Math.min(Number.isFinite(requestedLength) ? requestedLength : CHUNK_SIZE, MAX_DIRECT_BYTES));
        const end = Math.min(apk.size - 1, offset + safeLength - 1);
        streamFileSlice(req, res, apk.filePath, offset, end, apk.size, 200);
        return;
      }

      // 2. Standard HTTP Range header (bytes=start-end)
      const rangeHeader = req.headers.range;
      if (typeof rangeHeader === 'string' && rangeHeader.startsWith('bytes=')) {
        const [startStr, endStr] = rangeHeader.replace('bytes=', '').split('-');
        const start = startStr ? Number.parseInt(startStr, 10) : 0;
        const requestedEnd = endStr ? Number.parseInt(endStr, 10) : Math.min(apk.size - 1, start + CHUNK_SIZE - 1);
        if (!Number.isFinite(start) || !Number.isFinite(requestedEnd) || start < 0 || start >= apk.size || requestedEnd < start) {
          res.writeHead(416, { 'Content-Range': `bytes */${apk.size}` });
          res.end();
          return;
        }
        const end = Math.min(apk.size - 1, requestedEnd, start + MAX_DIRECT_BYTES - 1);
        streamFileSlice(req, res, apk.filePath, start, end, apk.size, 206);
        return;
      }

      // 3. Direct full download: if APK > 30 MiB, Cloud Run's HTTP/1.1 32 MiB response limit returns HTTP 500.
      //    Serve the lightweight auto-chunking download page instead so the download succeeds in browsers!
      if (apk.size > MAX_DIRECT_BYTES && req.method !== 'HEAD') {
        sendHtml(req, res, 200, renderPreviewPage(apk, true));
        return;
      }

      streamFileSlice(req, res, apk.filePath, 0, apk.size - 1, apk.size, 200, {
        'Content-Type': 'application/vnd.android.package-archive',
        'Content-Disposition': 'attachment; filename="KhataWise-debug.apk"',
      });
      return;
    }

    sendHtml(req, res, 200, renderPreviewPage(apk, false));
  } catch {
    if (!res.headersSent) {
      res.writeHead(200, { 'Content-Type': 'text/plain; charset=utf-8' });
    }
    res.end('KhataWise preview server ready');
  }
});

server.on('error', (err) => {
  if (err && err.code === 'EADDRINUSE') {
    process.exit(0);
  }
  process.exit(1);
});

server.listen(port, '0.0.0.0');
