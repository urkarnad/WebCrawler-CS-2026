package crawler.protocol;


import crawler.worker.PageScraper;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PageScraperTest {

    private final PageScraper scraper = new PageScraper();

    @Test
    void extractTitle_findsSimpleTitle() {
        String html = "<html><head><title>My Page</title></head><body></body></html>";
        assertEquals("My Page", scraper.extractTitle(html));
    }

    @Test
    void extractTitle_trimsWhitespace() {
        String html = "<title>  Spaced Title  </title>";
        assertEquals("Spaced Title", scraper.extractTitle(html));
    }

    @Test
    void extractTitle_isCaseInsensitive() {
        String html = "<TITLE>Upper Case Tag</TITLE>";
        assertEquals("Upper Case Tag", scraper.extractTitle(html));
    }

    @Test
    void extractTitle_returnsEmptyWhenNoTitleTag() {
        String html = "<html><body>No title here</body></html>";
        assertEquals("", scraper.extractTitle(html));
    }

    @Test
    void extractLinks_findsMultipleLinks() {
        String html = """
                <html><body>
                <a href="https://example.com/page1">Page 1</a>
                <a href="https://example.com/page2">Page 2</a>
                </body></html>
                """;

        List<String> links = scraper.extractLinks(html);

        assertEquals(2, links.size());
        assertTrue(links.contains("https://example.com/page1"));
        assertTrue(links.contains("https://example.com/page2"));
    }

    @Test
    void extractLinks_handlesSingleQuotes() {
        String html = "<a href='https://example.com/single'>Link</a>";
        List<String> links = scraper.extractLinks(html);
        assertEquals(List.of("https://example.com/single"), links);
    }

    @Test
    void extractLinks_handlesExtraAttributesBeforeHref() {
        String html = "<a class=\"nav-link\" href=\"https://example.com/page\">Link</a>";
        List<String> links = scraper.extractLinks(html);
        assertEquals(List.of("https://example.com/page"), links);
    }

    @Test
    void extractLinks_returnsEmptyListWhenNoLinks() {
        String html = "<html><body>No links here</body></html>";
        assertTrue(scraper.extractLinks(html).isEmpty());
    }
}
