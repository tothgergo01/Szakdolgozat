package com.example.gatecam;

public class ImageItem {
    public String timestamp;
    public String url;
    public String filename;

    public ImageItem(String timestamp, String url, String filename) {
        this.timestamp = timestamp;
        this.url = url;
        this.filename = filename;
    }
}
