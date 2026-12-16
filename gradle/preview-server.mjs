import http from 'node:http';
import fs from 'node:fs';
import path from 'node:path';

const rootDir = process.argv[2] || process.cwd();
const port = Number(process.env.PREVIEW_PORT || process.env.DEFAULT_APP_PORT || 3000);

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

const server = http.createServer((req, res) => {
  const urlPath = (req.url || '/').split('?')[0];

  if (urlPath === '/health') {
    const body = JSON.stringify({ status: 'ok' });
    res.writeHead(200, {
      'Content-Type': 'application/json; charset=utf-8',
      'Cache-Control': 'no-cache, no-store, must-revalidate',
      'Content-Length': Buffer.byteLength(body),
    });
    if (req.method === 'HEAD') {
      res.end();
    } else {
      res.end(body);
    }
    return;
  }

  const apk = findLatestApk();

  if (urlPath === '/KhataWise-debug.apk' || urlPath === '/app-debug.apk') {
    if (!apk) {
      const msg = 'APK not found';
      res.writeHead(404, { 'Content-Type': 'text/plain; charset=utf-8', 'Content-Length': Buffer.byteLength(msg) });
      res.end(req.method === 'HEAD' ? undefined : msg);
      return;
    }
    res.writeHead(200, {
      'Content-Type': 'application/vnd.android.package-archive',
      'Content-Disposition': 'attachment; filename="KhataWise-debug.apk"',
      'Content-Length': apk.size,
      'Cache-Control': 'no-cache, no-store, must-revalidate',
    });
    if (req.method === 'HEAD') {
      res.end();
    } else {
      fs.createReadStream(apk.filePath).pipe(res);
    }
    return;
  }

  const apkStatus = apk
    ? `Ready (${(apk.size / (1024 * 1024)).toFixed(2)} MB)`
    : 'Building debug APK...';

  const html = `<!doctype html>
<html lang="en">
<head>
  <meta charset="utf-8"/>
  <meta name="viewport" content="width=device-width,initial-scale=1"/>
  <title>KhataWise</title>
  <style>
    :root{color-scheme:dark}
    body{margin:0;min-height:100vh;display:flex;align-items:center;justify-content:center;background:#0F1720;color:#E8EEF5;font-family:-apple-system,BlinkMacSystemFont,"Segoe UI",Roboto,sans-serif;padding:24px;box-sizing:border-box}
    .card{background:#1A2330;border:1px solid #2A3646;border-radius:18px;max-width:460px;width:100%;padding:28px}
    .badge{display:inline-flex;align-items:center;gap:8px;background:#12372B;color:#6EE7B7;font-size:12px;font-weight:700;padding:6px 12px;border-radius:8px;text-transform:uppercase}
    .dot{width:8px;height:8px;border-radius:50%;background:#34D399}
    h1{margin:16px 0 8px;font-size:22px;color:#E8EEF5}
    p{margin:0 0 18px;font-size:14px;line-height:1.55;color:#9AA8BA}
    .meta{background:#243040;border:1px solid #2A3646;border-radius:12px;padding:14px 16px;font-size:13px;color:#E8EEF5;margin-bottom:20px}
    .btn{display:inline-flex;align-items:center;justify-content:center;width:100%;box-sizing:border-box;background:#0B7A55;color:#FFF;text-decoration:none;font-weight:700;font-size:15px;padding:14px 20px;border-radius:12px}
  </style>
</head>
<body>
  <div class="card">
    <div class="badge"><span class="dot"></span> Android Build Active</div>
    <h1>KhataWise (in.khatawise.store)</h1>
    <p>Native Android Jetpack Compose application compiled with JDK 21 &amp; Android SDK 36.</p>
    <div class="meta"><strong>APK Status:</strong> ${apkStatus}</div>
    <a class="btn" href="/KhataWise-debug.apk" download>Download Debug APK</a>
  </div>
</body>
</html>`;

  const body = Buffer.from(html, 'utf8');
  res.writeHead(200, {
    'Content-Type': 'text/html; charset=utf-8',
    'Cache-Control': 'no-cache, no-store, must-revalidate',
    'Content-Length': body.length,
  });
  if (req.method === 'HEAD') {
    res.end();
  } else {
    res.end(body);
  }
});

server.on('error', (err) => {
  if (err && err.code === 'EADDRINUSE') {
    process.exit(0);
  }
  process.exit(1);
});

server.listen(port, '0.0.0.0');
