package com.titangym.ecommerce.service;

/**
 * Turns a User-Agent into a short label such as "Chrome on Windows". Only the label is stored, never the raw
 * User-Agent.
 */
final class DeviceLabels {

    static final String UNKNOWN_DEVICE = "Unknown device";
    private static final int MAX_LENGTH = 120;

    private DeviceLabels() {
    }

    static String fromUserAgent(String userAgent) {
        if (userAgent == null || userAgent.isBlank()) {
            return UNKNOWN_DEVICE;
        }
        String browser = browser(userAgent);
        String os = os(userAgent);
        String label = os == null ? browser : browser + " on " + os;
        return label.length() > MAX_LENGTH ? label.substring(0, MAX_LENGTH) : label;
    }

    // Order matters: Edge and Opera also say "Chrome"; Chrome also says "Safari".
    private static String browser(String ua) {
        if (ua.contains("Edg/") || ua.contains("Edge/")) {
            return "Edge";
        }
        if (ua.contains("OPR/") || ua.contains("Opera")) {
            return "Opera";
        }
        if (ua.contains("Firefox/") || ua.contains("FxiOS/")) {
            return "Firefox";
        }
        if (ua.contains("Chrome/") || ua.contains("CriOS/")) {
            return "Chrome";
        }
        if (ua.contains("Safari/")) {
            return "Safari";
        }
        return "Unknown browser";
    }

    // Order matters: Android also says "Linux"; iOS also says "Mac OS X".
    private static String os(String ua) {
        if (ua.contains("Windows")) {
            return "Windows";
        }
        if (ua.contains("Android")) {
            return "Android";
        }
        if (ua.contains("iPhone") || ua.contains("iPad")) {
            return "iOS";
        }
        if (ua.contains("Mac OS X") || ua.contains("Macintosh")) {
            return "macOS";
        }
        if (ua.contains("CrOS")) {
            return "ChromeOS";
        }
        if (ua.contains("Linux")) {
            return "Linux";
        }
        return null;
    }
}
