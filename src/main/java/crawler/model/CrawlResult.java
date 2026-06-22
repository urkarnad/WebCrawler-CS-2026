package crawler.model;

import java.util.List;

public class CrawlResult {
    public int taskId;
    public String title;
    public String rawContent;
    public List<String> foundLinks;

    public CrawlResult(int taskId, String title, String rawContent, List<String> foundLinks) {
        this.taskId = taskId;
        this.title = title;
        this.rawContent = rawContent;
        this.foundLinks = foundLinks;
    }
}
