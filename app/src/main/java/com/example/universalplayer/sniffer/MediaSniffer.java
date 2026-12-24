package com.example.universalplayer.sniffer;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

public class MediaSniffer {

    private static final Pattern MEDIA_URL_PATTERN = Pattern.compile(
            "(https?://[^\"'\\s<>()]+\\.(?:m3u8|mpd|mp4|webm|m4v|mp3|m4a|aac|ogg)(?:\\?[^\"'\\s<>()]*)?)",
            Pattern.CASE_INSENSITIVE
    );

    private final OkHttpClient client;

    public MediaSniffer() {
        this.client = new OkHttpClient.Builder()
                .followRedirects(true)
                .followSslRedirects(true)
                .build();
    }

    public List<SniffedMedia> sniffUrl(String targetUrl, String referer, String cookies, String acceptLanguage) throws IOException {
        Request.Builder requestBuilder = new Request.Builder()
                .url(targetUrl)
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/128.0.0.0 Mobile Safari/537.36");
        if (referer != null && !referer.isEmpty()) {
            requestBuilder.header("Referer", referer);
        }
        if (cookies != null && !cookies.isEmpty()) {
            requestBuilder.header("Cookie", cookies);
        }
        if (acceptLanguage != null && !acceptLanguage.isEmpty()) {
            requestBuilder.header("Accept-Language", acceptLanguage);
        }
        Request request = requestBuilder.build();

        try (Response response = client.newCall(request).execute()) {
            if (!response.isSuccessful() || response.body() == null) {
                throw new IOException("Failed to fetch page: HTTP " + response.code());
            }

            String html = response.body().string();
            Document doc = Jsoup.parse(html, targetUrl);
            Map<String, SniffedMedia> found = new LinkedHashMap<>();

            String pageTitle = doc.title() != null && !doc.title().isEmpty()
                    ? doc.title().trim()
                    : targetUrl;

            // 1. Inspect <video>, <audio>, and nested <source> tags
            Elements mediaTags = doc.select("video, audio, video > source, audio > source");
            for (Element tag : mediaTags) {
                String src = tag.absUrl("src");
                if (src.isEmpty()) {
                    src = tag.absUrl("data-src");
                }
                if (!src.isEmpty()) {
                    String label = tag.attr("title");
                    if (label.isEmpty()) {
                        label = pageTitle;
                    }
                    addItem(found, label, src, "DOM Media Tag");
                }
            }

            // 2. Inspect <a href> links pointing directly to media/streams
            Elements links = doc.select("a[href]");
            for (Element link : links) {
                String absHref = link.absUrl("href");
                if (looksLikeMedia(absHref)) {
                    String text = link.text().trim();
                    String label = text.isEmpty() ? pageTitle : text;
                    addItem(found, label, absHref, "Link");
                }
            }

            // 3. Scan raw HTML/scripts for manifest & stream URLs
            Matcher matcher = MEDIA_URL_PATTERN.matcher(html);
            int index = 1;
            while (matcher.find()) {
                String matchedUrl = matcher.group(1);
                if (matchedUrl != null) {
                    String cleanUrl = matchedUrl.replace("\\/", "/");
                    addItem(found, pageTitle + " #" + index++, cleanUrl, "Script/HTML");
                }
            }

            return new ArrayList<>(found.values());
        }
    }

    private String cleanUrl(String url) {
        if (url == null || url.isEmpty()) {
            return null;
        }
        String cleaned = url.trim();
        // Unescape JSON-style slashes and entities commonly found in raw HTML/JS
        cleaned = cleaned.replace("\\/", "/");
        cleaned = cleaned.replace("\\u0026", "&");
        // Trim trailing quotes, brackets, backslashes, whitespace
        cleaned = cleaned.replaceAll("['\"\\\\<>]+$", "").trim();
        if (cleaned.isEmpty()) {
            return null;
        }
        String lower = cleaned.toLowerCase(Locale.ROOT);
        if (lower.startsWith("blob:") || lower.startsWith("data:")) {
            return null;
        }
        return cleaned;
    }

    private boolean isValidMediaUrl(String url) {
        if (url == null || url.isEmpty()) {
            return false;
        }
        String lower = url.toLowerCase(Locale.ROOT);
        String path = lower.split("\\?")[0].split("#")[0];
        // Reject non-media asset extensions
        if (path.endsWith(".js") || path.endsWith(".css") || path.endsWith(".json")
                || path.endsWith(".html") || path.endsWith(".htm")
                || path.endsWith(".png") || path.endsWith(".jpg") || path.endsWith(".jpeg")
                || path.endsWith(".webp") || path.endsWith(".svg") || path.endsWith(".gif")
                || path.endsWith(".woff") || path.endsWith(".woff2") || path.endsWith(".ttf")
                || path.endsWith(".otf") || path.endsWith(".xml")) {
            return false;
        }
        // Must look like a media/resource URL
        return path.contains(".") && (path.endsWith(".m3u8") || path.endsWith(".mpd")
                || path.endsWith(".mp4") || path.endsWith(".webm") || path.endsWith(".m4v")
                || path.endsWith(".mp3") || path.endsWith(".m4a") || path.endsWith(".aac")
                || path.endsWith(".ogg") || path.endsWith(".wav") || path.endsWith(".ts")
                || lower.contains("manifest") || lower.contains("playlist"));
    }

    private void addItem(Map<String, SniffedMedia> map, String title, String url, String sourceTag) {
        String cleaned = cleanUrl(url);
        if (cleaned == null || !isValidMediaUrl(cleaned) || map.containsKey(cleaned)) {
            return;
        }
        map.put(cleaned, new SniffedMedia(title, cleaned, detectType(cleaned), sourceTag));
    }

    private boolean looksLikeMedia(String url) {
        return detectType(url) != SniffedMedia.MediaType.OTHER;
    }

    private SniffedMedia.MediaType detectType(String url) {
        String lower = url.toLowerCase(Locale.ROOT);
        if (lower.contains(".m3u8")) {
            return SniffedMedia.MediaType.HLS;
        }
        if (lower.contains(".mpd")) {
            return SniffedMedia.MediaType.DASH;
        }
        if (lower.contains(".mp3") || lower.contains(".m4a") || lower.contains(".aac") || lower.contains(".ogg")) {
            return SniffedMedia.MediaType.AUDIO;
        }
        if (lower.contains(".mp4") || lower.contains(".webm") || lower.contains(".m4v")) {
            return SniffedMedia.MediaType.VIDEO;
        }
        return SniffedMedia.MediaType.OTHER;
    }
}
