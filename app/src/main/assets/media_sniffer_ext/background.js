const MEDIA_PATTERNS = [
  /\.m3u8/i, /\.mpd/i, /\.mp4/i, /\.webm/i, /\.m4s/i,
  /\.mp3/i, /\.aac/i, /\.ogg/i,
  /manifest/i, /master\.m3u8/i, /index\.m3u8/i, /playlist\.m3u8/i, /\.ism\/Manifest/i
];

function isMediaUrl(url) {
  if (!url) return false;
  if (/\.ts($|\?)/i.test(url)) return false;
  return MEDIA_PATTERNS.some(p => p.test(url));
}

function onBeforeRequest(details) {
  const url = details.url || '';
  if (!isMediaUrl(url)) return;
  const message = {
    url: url,
    pageUrl: details.originUrl || details.documentUrl || '',
    title: ''
  };
  try {
    browser.runtime.sendNativeMessage('universalSniffer', message);
  } catch (e) {}
}

browser.webRequest.onBeforeRequest.addListener(onBeforeRequest, {
  urls: ['<all_urls>']
});

browser.runtime.onMessage.addListener((message, sender) => {
  try {
    if (message && message.url) {
      const payload = {
        url: message.url,
        pageUrl: message.pageUrl || (sender.tab ? sender.tab.url : '') || '',
        title: message.title || ''
      };
      if (message.kind === "video_page") {
        payload.kind = "video_page";
      }
      browser.runtime.sendNativeMessage('universalSniffer', payload);
    }
  } catch (e) {}
});
