package crawler.server;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class Blacklist {
    private final Set<String> blockedDomains = ConcurrentHashMap.newKeySet();

    public void addDomain(String domain) {
        blockedDomains.add(normalize(domain));
    }

    public void removeDomain(String domain) {
        blockedDomains.remove(normalize(domain));
    }

    public boolean isAllowed(String url) {
        String host = extractHost(url);
        if (host == null) {
            return false;
        }
        return !blockedDomains.contains(host);
    }

    public Set<String> getBlockedDomains() {
        return Set.copyOf(blockedDomains);
    }

    private String extractHost(String url) {
        try {
            String host = new URI(url).getHost();
            return host != null ? normalize(host) : null;
        } catch (URISyntaxException e) {
            return null;
        }
    }

    private String normalize(String domain) {
        return domain.toLowerCase().trim();
    }
}
