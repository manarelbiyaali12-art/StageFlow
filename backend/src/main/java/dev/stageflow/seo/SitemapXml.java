package dev.stageflow.seo;

import java.net.URI;
import java.util.List;

/** Pure XML generator; URLs are built from the configured origin, never Host headers. */
public final class SitemapXml {
    private SitemapXml() {}
    public static String origin(String value) {
        URI uri = URI.create(value);
        if (!"https".equals(uri.getScheme()) || uri.getHost() == null || uri.getUserInfo() != null
            || uri.getQuery() != null || uri.getFragment() != null
            || !(uri.getPath().isEmpty() || "/".equals(uri.getPath()))) {
            throw new IllegalArgumentException("SEO requires an HTTPS origin without credentials, path, query or fragment");
        }
        return "https://" + uri.getRawAuthority();
    }
    private static String escape(String value) {
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&apos;");
    }
    public static String render(String base, List<String> paths, boolean index) {
        String root = index ? "sitemapindex" : "urlset";
        String element = index ? "sitemap" : "url";
        StringBuilder xml = new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<" + root + " xmlns=\"http://www.sitemaps.org/schemas/sitemap/0.9\">");
        for (String path : paths) {
            if (!path.startsWith("/") || path.startsWith("//")) throw new IllegalArgumentException("Relative path required");
            xml.append('<').append(element).append("><loc>").append(escape(base + path)).append("</loc></").append(element).append('>');
        }
        return xml.append("</").append(root).append('>').toString();
    }
}
