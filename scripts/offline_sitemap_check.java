import dev.stageflow.seo.SitemapXml;
import java.util.List;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
class OfflineSitemapCheck {
    public static void main(String[] args) throws Exception {
        int checks = 0;
        if (!SitemapXml.origin("https://example.com/").equals("https://example.com")) throw new AssertionError(); checks++;
        for (String bad: List.of("http://example.com", "https://a@example.com", "https://example.com/a", "https://example.com?q=x", "https://example.com#x", "https:///", "https://example.com:bad")) {
            try { SitemapXml.origin(bad); throw new AssertionError(bad); } catch (IllegalArgumentException expected) { checks++; }
        }
        String xml = SitemapXml.render("https://example.com", List.of("/internships/42", "/internships/77?q=x&y=z"), false);
        var factory = DocumentBuilderFactory.newInstance(); factory.setNamespaceAware(true);
        var parsed = factory.newDocumentBuilder().parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
        if (parsed.getElementsByTagNameNS("http://www.sitemaps.org/schemas/sitemap/0.9","loc").getLength()!=2) throw new AssertionError(); checks++;
        if (!xml.contains("&amp;y=z")) throw new AssertionError(); checks++;
        try { SitemapXml.render("https://example.com",List.of("//bad.example"),false); throw new AssertionError(); } catch (IllegalArgumentException expected) {checks++;}
        if (!SitemapXml.render("https://example.com",List.of("/sitemap-pages.xml"),true).contains("<sitemapindex")) throw new AssertionError(); checks++;
        System.out.println("PASS: " + checks + " isolated Java checks (SitemapXml; no Spring/DB).");
    }
}
