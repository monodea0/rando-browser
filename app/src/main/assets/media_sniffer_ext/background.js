const MEDIA_PATTERNS = [
  /\.m3u8($|\?)/i,
  /\.mpd($|\?)/i,
  /\.mp4($|\?)/i,
  /\.webm($|\?)/i,
  /\.m4v($|\?)/i,
  /\.m4a($|\?)/i,
  /\.mp3($|\?)/i,
  /\.aac($|\?)/i,
  /\.ogg($|\?)/i,
  /master\.m3u8/i,
  /index\.m3u8/i,
  /playlist\.m3u8/i,
  /\.ism\/Manifest/i
];

const MEDIA_MIME_RE = /(video\/|audio\/|mpegurl|dash\+xml|f4m)/i;
const requestHeadersById = new Map();
const seenMediaKeys = new Set();

function isBlockedOrSegmentUrl(url) {
  if (!url) return true;
  const lower = url.toLowerCase();
  if (lower.startsWith('blob:') || lower.startsWith('data:')) return true;
  if (/\.(ts|m4s|key|vtt|srt|png|jpg|jpeg|webp|gif|css|js|woff2?)($|\?)/i.test(url)) {
    return true;
  }
  return false;
}

function isMediaUrl(url, mimeType = '') {
  if (!url || isBlockedOrSegmentUrl(url)) return false;
  if (MEDIA_MIME_RE.test(mimeType)) return true;
  return MEDIA_PATTERNS.some((p) => p.test(url));
}

function headerValue(headers, name) {
  if (!Array.isArray(headers)) return '';
  const target = name.toLowerCase();
  const found = headers.find((h) => h && h.name && h.name.toLowerCase() === target);
  return found && found.value ? String(found.value) : '';
}

function dedupeKey(url) {
  try {
    const u = new URL(url);
    return `${u.origin}${u.pathname}`;
  } catch (_) {
    return url.split('?')[0];
  }
}

async function resolveCookieHeader(url, headerCookie) {
  if (headerCookie) return headerCookie;
  if (!browser.cookies || !browser.cookies.getAll) return '';
  try {
    const cookies = await browser.cookies.getAll({ url });
    if (!Array.isArray(cookies) || cookies.length === 0) return '';
    return cookies.map((c) => `${c.name}=${c.value}`).join('; ');
  } catch (_) {
    return '';
  }
}

function sendNative(payload) {
  try {
    browser.runtime.sendNativeMessage('universalSniffer', payload);
  } catch (_) {}
}

browser.webRequest.onSendHeaders.addListener(
  (details) => {
    if (isBlockedOrSegmentUrl(details.url)) return;
    requestHeadersById.set(details.requestId, {
      referer: headerValue(details.requestHeaders, 'Referer'),
      origin: headerValue(details.requestHeaders, 'Origin'),
      cookie: headerValue(details.requestHeaders, 'Cookie'),
      userAgent: headerValue(details.requestHeaders, 'User-Agent')
    });
  },
  { urls: ['<all_urls>'] },
  ['requestHeaders']
);

browser.webRequest.onHeadersReceived.addListener(
  async (details) => {
    const url = details.url || '';
    const reqMeta = requestHeadersById.get(details.requestId) || {};
    requestHeadersById.delete(details.requestId);

    if (details.statusCode < 200 || details.statusCode >= 400) return;

    const mimeType = headerValue(details.responseHeaders, 'Content-Type');
    if (mimeType.toLowerCase().includes('text/html')) return;
    if (!isMediaUrl(url, mimeType)) return;

    const key = dedupeKey(url);
    if (seenMediaKeys.has(key)) return;
    seenMediaKeys.add(key);

    const pageUrl = details.originUrl || details.documentUrl || reqMeta.referer || '';
    const cookie = await resolveCookieHeader(url, reqMeta.cookie);

    sendNative({
      kind: 'media_response',
      url,
      pageUrl,
      title: '',
      mimeType,
      referer: reqMeta.referer || pageUrl,
      origin: reqMeta.origin || '',
      cookie,
      userAgent: reqMeta.userAgent || ''
    });
  },
  { urls: ['<all_urls>'] },
  ['responseHeaders']
);

browser.webRequest.onErrorOccurred.addListener(
  (details) => {
    requestHeadersById.delete(details.requestId);
  },
  { urls: ['<all_urls>'] }
);

browser.runtime.onMessage.addListener((message, sender) => {
  try {
    if (!message || !message.url) return;
    const payload = {
      url: message.url,
      pageUrl: message.pageUrl || (sender.tab ? sender.tab.url : '') || '',
      title: message.title || ''
    };
    if (message.kind === 'video_page') {
      payload.kind = 'video_page';
    }
    sendNative(payload);
  } catch (_) {}
});
