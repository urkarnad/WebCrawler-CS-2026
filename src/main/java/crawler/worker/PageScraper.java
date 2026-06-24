package crawler.worker;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;

import java.util.ArrayList;
import java.util.List;


public class PageScraper {

    public String extractTitle(String html) {
        Document doc = Jsoup.parse(html);
        return doc.title().trim();
    }

    public List<String> extractLinks(String html, String baseUrl) {
        Document doc = Jsoup.parse(html, baseUrl);
        Elements anchors = doc.select("a[href]");
        List<String> links = new ArrayList<>();
        for (Element anchor : anchors) {
            String href = anchor.absUrl("href");
            if (!href.isBlank()) {
                links.add(href);
            }
        }
        return links;
    }
}
