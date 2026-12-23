(function() {
  const seen = new Set();
  const MEDIA_EXT = /\.(m3u8|mpd|mp4|webm|m4s|mp3|aac|ogg)($|\?)/i;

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
})();
