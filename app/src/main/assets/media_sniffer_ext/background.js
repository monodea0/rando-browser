const MEDIA_EXT_RE = /\.(m3u8|mpd|mp4|webm|m4v|m4a|mp3|aac|ogg|flac|mov|mkv)(\?|#|$)/i;
const MANIFEST_HINT_RE = /(master\.m3u8|index\.m3u8|playlist\.m3u8|\.ism\/manifest|manifest\.mpd)/i;
const MEDIA_MIME_RE = /(video\/|audio\/|application\/vnd\.apple\.mpegurl|application\/x-mpegurl|application\/dash\+xml|application\/f4m)/i;

const BLOCKED_EXT_RE = /\.(ts|m4s|m4i|key|vtt|srt|ass|png|jpe?g|webp|gif|avif|svg|ico|css|js|mjs|json|woff2?|ttf|eot|map)($|\?)/i;
const AD_HOST_RE = /(doubleclick|googlesyndication|adservice|pagead|analytics|sentry|telemetry|scorecardresearch|taboola|outbrain)/i;

const inflightRequests = new Map();
const emittedByKey = new Map();
const MAX_CACHE_SIZE = 2000;

function isBlobOrData(url) {
  const lower = (url || '').toLowerCase();
  return lower.startsWith('blob:') || lower.startsWith('data:');
}

function isJunkUrl(url) {
  if (!url || isBlobOrData(url)) return true;
  if (AD_HOST_RE.test(url)) return true;
  if (BLOCKED_EXT_RE.test(url)) return true;
  return false;
}

function isMediaCandidate(url, mimeType = '') {
  if (isJunkUrl(url)) return false;
  if (MEDIA_MIME_RE.test(mimeType)) return true;
  return MEDIA_EXT_RE.test(url) || MANIFEST_HINT_RE.test(url);
}

function headerValue(headers, name) {
  if (!Array.isArray(headers)) return '';
  const target = name.toLowerCase();
  const found = headers.find((h) => h && h.name && h.name.toLowerCase() === target);
  return found && found.value ? String(found.value) : '';
}

function scoreUrl(url, mimeType = '') {
  const lower = url.toLowerCase();
  const mime = mimeType.toLowerCase();
  let score = 10;
  if (lower.includes('master.m3u8') || mime.includes('mpegurl')) score += 50;
  else if (lower.includes('.m3u8') || lower.includes('.mpd') || mime.includes('dash+xml')) score += 40;
  else if (/\.(mp4|webm|mkv|mov)(\?|#|$)/i.test(lower) || mime.startsWith('video/')) score += 35;
  else if (/\.(m4a|mp3|aac|ogg|flac)(\?|#|$)/i.test(lower) || mime.startsWith('audio/')) score += 20;
  if (/(1080|2160|4k|uhd|high|hd|chunklist)/i.test(lower)) score += 10;
  if (/(preview|thumb|sprite|poster|trailer_thumb)/i.test(lower)) score -= 30;
  return score;
}

function dedupeKey(url) {
  try {
    const parsed = new URL(url);
    return `${parsed.origin}${parsed.pathname}`.toLowerCase();
  } catch (_) {
    return url.split('?')[0].toLowerCase();
  }
}

function pruneCache() {
  if (emittedByKey.size <= MAX_CACHE_SIZE) return;
  const keys = emittedByKey.keys();
  for (let i = 0; i < 400; i++) {
    const next = keys.next();
    if (next.done) break;
    emittedByKey.delete(next.value);
  }
}

async function resolveCookies(url, headerCookie) {
  if (headerCookie && headerCookie.trim()) return headerCookie.trim();
  if (!browser.cookies || !browser.cookies.getAll) return '';
  try {
    const list = await browser.cookies.getAll({ url });
    if (!Array.isArray(list) || list.length === 0) return '';
    return list.map((c) => `${c.name}=${c.value}`).join('; ');
  } catch (_) {
    return '';
  }
}

function sendNative(payload) {
  try {
    browser.runtime.sendNativeMessage('universalSniffer', payload);
  } catch (_) {}
}

browser.webRequest.onBeforeRequest.addListener(
  (details) => {
    if (isJunkUrl(details.url)) return;
    inflightRequests.set(details.requestId, {
      url: details.url,
      originUrl: details.originUrl || details.documentUrl || '',
      tabId: details.tabId,
      referer: '',
      origin: '',
      cookie: '',
      userAgent: ''
    });
  },
  { urls: ['<all_urls>'] }
);

browser.webRequest.onSendHeaders.addListener(
  (details) => {
    const entry = inflightRequests.get(details.requestId);
    if (!entry) return;
    entry.referer = headerValue(details.requestHeaders, 'Referer') || entry.originUrl;
    entry.origin = headerValue(details.requestHeaders, 'Origin');
    entry.cookie = headerValue(details.requestHeaders, 'Cookie');
    entry.userAgent = headerValue(details.requestHeaders, 'User-Agent');
  },
  { urls: ['<all_urls>'] },
  ['requestHeaders']
);

browser.webRequest.onHeadersReceived.addListener(
  async (details) => {
    const entry = inflightRequests.get(details.requestId) || {
      url: details.url,
      originUrl: details.originUrl || details.documentUrl || '',
      tabId: details.tabId,
      referer: '',
      origin: '',
      cookie: '',
      userAgent: ''
    };
    inflightRequests.delete(details.requestId);

    const url = details.url || entry.url || '';
    if (details.statusCode < 200 || details.statusCode >= 400) return;

    const mimeType = headerValue(details.responseHeaders, 'Content-Type');
    const lowerMime = mimeType.toLowerCase();
    if (lowerMime.includes('text/html') || lowerMime.includes('application/json')) return;
    if (!isMediaCandidate(url, mimeType)) return;

    const score = scoreUrl(url, mimeType);
    if (score < 5) return;

    const key = dedupeKey(url);
    const prevScore = emittedByKey.get(key);
    if (prevScore !== undefined && prevScore >= score) return;
    emittedByKey.set(key, score);
    pruneCache();

    const pageUrl = entry.originUrl || details.documentUrl || entry.referer || url;
    const cookie = await resolveCookies(url, entry.cookie);

    const headers = {};
    if (entry.referer) headers['Referer'] = entry.referer;
    if (entry.origin) headers['Origin'] = entry.origin;
    if (cookie) headers['Cookie'] = cookie;
    if (entry.userAgent) headers['User-Agent'] = entry.userAgent;

    sendNative({
      kind: 'media_response',
      url,
      pageUrl,
      title: '',
      mimeType,
      score,
      referer: entry.referer || pageUrl,
      origin: entry.origin || '',
      cookie,
      userAgent: entry.userAgent || '',
      headers
    });
  },
  { urls: ['<all_urls>'] },
  ['responseHeaders']
);

browser.webRequest.onErrorOccurred.addListener(
  (details) => {
    inflightRequests.delete(details.requestId);
  },
  { urls: ['<all_urls>'] }
);

browser.runtime.onMessage.addListener((message, sender) => {
  try {
    if (!message || !message.url) return;
    const pageUrl = message.pageUrl || (sender && sender.tab ? sender.tab.url : '') || '';
    const payload = {
      url: message.url,
      pageUrl,
      title: message.title || ''
    };
    if (message.kind === 'video_page') {
      payload.kind = 'video_page';
    }
    if (message.mimeType) payload.mimeType = message.mimeType;
    if (message.referer) payload.referer = message.referer;
    sendNative(payload);
  } catch (_) {}
});
