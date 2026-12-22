package dev.stageflow.auth;

/**
 * Turns a raw User-Agent into a coarse, language-neutral label such as "Chrome · Windows".
 * The raw header is never stored: it is a fingerprinting vector and the user only needs to recognise a device.
 * Pure function (no Spring), easy to unit-test.
 */
public final class DeviceLabel {

    static final String UNKNOWN = "Unknown device";

    private DeviceLabel() { }

    public static String from(String userAgent) {
        if (userAgent == null || userAgent.isBlank()) return UNKNOWN;
        String ua = userAgent;
        String browser = browser(ua);
        String os = os(ua);
        if (browser == null && os == null) return UNKNOWN;
        if (browser == null) return os;
        if (os == null) return browser;
        return browser + " · " + os; // neutral separator: the UI translates only "Unknown device"
    }

    // Order matters: Edge and Opera also contain "Chrome", Chrome also contains "Safari".
    private static String browser(String ua) {
        if (ua.contains("Edg/") || ua.contains("EdgA/") || ua.contains("EdgiOS/")) return "Edge";
        if (ua.contains("OPR/") || ua.contains("Opera")) return "Opera";
        if (ua.contains("Firefox/") || ua.contains("FxiOS/")) return "Firefox";
        if (ua.contains("Chrome/") || ua.contains("CriOS/")) return "Chrome";
        if (ua.contains("Safari/")) return "Safari";
        return null;
    }

    // Order matters: iPhone UAs contain "like Mac OS X"; Android UAs contain "Linux".
    private static String os(String ua) {
        if (ua.contains("iPhone") || ua.contains("iPad") || ua.contains("iPod")) return "iOS";
        if (ua.contains("Android")) return "Android";
        if (ua.contains("Windows")) return "Windows";
        if (ua.contains("Mac OS X") || ua.contains("Macintosh")) return "macOS";
        if (ua.contains("CrOS")) return "ChromeOS";
        if (ua.contains("Linux") || ua.contains("X11")) return "Linux";
        return null;
    }
}
