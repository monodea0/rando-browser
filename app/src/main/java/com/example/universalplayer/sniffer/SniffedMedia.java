package com.example.universalplayer.sniffer;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public class SniffedMedia {
    public enum MediaType {
        VIDEO,
        AUDIO,
        HLS,
        DASH,
        OTHER
    }

    private final String title;
    private final String url;
    private final MediaType type;
    private final String sourceTag;
    private final String mimeType;
    private final String cookies;
    private final String userAgent;
    private final String referer;
    private final String origin;
    private final Map<String, String> headers;

    public SniffedMedia(String title, String url, MediaType type, String sourceTag) {
        this(title, url, type, sourceTag, "", "", "", "", "", Collections.emptyMap());
    }

    public SniffedMedia(
            String title,
            String url,
            MediaType type,
            String sourceTag,
            String mimeType,
            String cookies,
            String userAgent,
            String referer,
            String origin,
            Map<String, String> headers
    ) {
        this.title = title;
        this.url = url;
        this.type = type;
        this.sourceTag = sourceTag;
        this.mimeType = mimeType != null ? mimeType : "";
        this.cookies = cookies != null ? cookies : "";
        this.userAgent = userAgent != null ? userAgent : "";
        this.referer = referer != null ? referer : "";
        this.origin = origin != null ? origin : "";
        this.headers = headers != null
                ? Collections.unmodifiableMap(new LinkedHashMap<>(headers))
                : Collections.emptyMap();
    }

    public String getTitle() { return title; }
    public String getUrl() { return url; }
    public MediaType getType() { return type; }
    public String getSourceTag() { return sourceTag; }
    public String getMimeType() { return mimeType; }
    public String getCookies() { return cookies; }
    public String getUserAgent() { return userAgent; }
    public String getReferer() { return referer; }
    public String getOrigin() { return origin; }
    public Map<String, String> getHeaders() { return headers; }
}
