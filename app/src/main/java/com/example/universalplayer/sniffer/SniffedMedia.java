package com.example.universalplayer.sniffer;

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

    public SniffedMedia(String title, String url, MediaType type, String sourceTag) {
        this.title = title;
        this.url = url;
        this.type = type;
        this.sourceTag = sourceTag;
    }

    public String getTitle() {
        return title;
    }

    public String getUrl() {
        return url;
    }

    public MediaType getType() {
        return type;
    }

    public String getSourceTag() {
        return sourceTag;
    }
}
