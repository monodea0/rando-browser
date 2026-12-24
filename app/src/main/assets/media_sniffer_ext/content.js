(function() {
  const seen = new Set();
  const seenPageLinks = new Set();
  const MEDIA_EXT = /\.(m3u8|mpd|mp4|webm|m4s|mp3|aac|ogg)($|\?)/i;
  const VIDEO_PAGE_PATH = /(^|\/)(video|watch|av|clip|media|reel)(\/|$|\?)/i;
  const VIDEO_PAGE_TEXT = /(Watch:|^Video|\bVideo\b)/i;

  function send(url, pageUrl, title) {
    if (!url || seen.has(url)) return;
    if (/^blob:/i.test(url)) return;
    seen.add(url);
    try {
      browser.runtime.sendMessage({
        url: url,
        pageUrl: pageUrl || location.href,
        title: title || document.title
      });
    } catch (e) {}
  }

  function sendVideoPage(a) {
    if (!a || !a.href) return;
    const url = a.href;
    if (seenPageLinks.has(url)) return;
    if (/^(blob:|data:|javascript:|mailto:|#)/i.test(url)) return;
    if (/^(login|signin|signup|register|account|logout|cart|checkout|search|about|privacy|terms|contact|help|support|download|upload|install|api|feed|rss|sitemap|robots|favicon|manifest|sw\.js|worker)/i.test(url)) return;

    const path = new URL(url).pathname.toLowerCase();
    const text = (a.innerText || a.title || "").trim();
    const isLikelyVideoPage = VIDEO_PAGE_PATH.test(path) || VIDEO_PAGE_TEXT.test(text);
    if (!isLikelyVideoPage) return;

    const img = a.querySelector('img');
    if (img) return;

    seenPageLinks.add(url);
    if (seenPageLinks.size > 15) return;

    try {
      browser.runtime.sendMessage({
        kind: "video_page",
        url: url,
        pageUrl: location.href,
        title: text || document.title
      });
    } catch (e) {}
  }

  document.querySelectorAll('video, audio, source').forEach(el => {
    const src = el.src || el.currentSrc || el.getAttribute('src');
    if (src && !/^blob:/i.test(src)) send(src, location.href, document.title);
  });

  try {
    performance.getEntriesByType('resource').forEach(entry => {
      const url = entry.name;
      if (url && MEDIA_EXT.test(url)) send(url, location.href, document.title);
    });
  } catch (e) {}

  try {
    document.querySelectorAll('a[href]').forEach(a => {
      sendVideoPage(a);
    });
  } catch (e) {}
})();
