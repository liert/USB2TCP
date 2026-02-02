package com.github.usb2tcp.ui;

public class LogEntry {
    private final long timestampMs;
    private final String direction;
    private final String hex;

    public LogEntry(long timestampMs, String direction, String hex) {
        this.timestampMs = timestampMs;
        this.direction = direction;
        this.hex = hex;
    }

    public long getTimestampMs() {
        return timestampMs;
    }

    public String getDirection() {
        return direction;
    }

    public String getHex() {
        return hex;
    }
}
