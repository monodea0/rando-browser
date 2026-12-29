(() => {
  const MEDIA_RE = /\.(m3u8|mpd|mp4|webm|m4v|m4a|mp3|aac|ogg|flac)(\?|#|$)/i;
  const reported = new Set();

  function collectShadowRoots(root, out = []) {
    if (!root || !root.querySelectorAll) return out;
    const all = root.querySelectorAll('*');
    for (const el of all) {
      if (el.shadowRoot) {
        out.push(el.shadowRoot);
        collectShadowRoots(el.shadowRoot, out);
      }
    }
    return out;
  }

  function emitMedia(url, title, mimeType = '') {
    if (!url || typeof url !== 'string') return;
    const trimmed = url.trim();
    if (!trimmed || trimmed.startsWith('blob:') || trimmed.startsWith('data:')) return;
    if (reported.has(trimmed)) return;
    reported.add(trimmed);
    try {
      browser.runtime.sendMessage({
        kind: 'media_dom',
        url: trimmed,
        pageUrl: location.href,
        title: title || document.title || '',
        mimeType,
        referer: location.href
      });
    } catch (_) {}
  }

  function scanDom() {
    const roots = [document, ...collectShadowRoots(document)];
    const pageTitle = (document.title || '').trim();

    for (const root of roots) {
      const mediaEls = root.querySelectorAll('video, audio, source, track');
      for (const el of mediaEls) {
        const src =
          el.currentSrc ||
          el.getAttribute('src') ||
          el.getAttribute('data-src') ||
          el.getAttribute('data-lazy-src') ||
          '';
        if (src && !src.startsWith('blob:')) {
          const title = el.getAttribute('title') || pageTitle;
          emitMedia(src, title, el.getAttribute('type') || '');
        }
      }
    }

    try {
      const entries = performance.getEntriesByType('resource') || [];
      for (const entry of entries) {
        if (entry && entry.name && MEDIA_RE.test(entry.name)) {
          emitMedia(entry.name, pageTitle);
        }
      }
    } catch (_) {}

    const hasVideo = document.querySelector('video') !== null;
    if (hasVideo && !reported.has('__page__:' + location.href)) {
      reported.add('__page__:' + location.href);
      try {
        browser.runtime.sendMessage({
          kind: 'video_page',
          url: location.href,
          pageUrl: location.href,
          title: pageTitle,
          referer: location.href
        });
      } catch (_) {}
    }
  }

  const observer = new MutationObserver(() => scanDom());
  observer.observe(document.documentElement || document.body, {
    childList: true,
    subtree: true,
    attributes: true,
    attributeFilter: ['src', 'data-src', 'data-lazy-src']
  });

  if (document.readyState === 'complete' || document.readyState === 'interactive') {
    scanDom();
  } else {
    window.addEventListener('DOMContentLoaded', scanDom, { once: true });
  }
  setInterval(scanDom, 2500);
})();
