package com.example.demo.service;

import com.example.demo.model.ActivityItem;
import com.example.demo.model.ActivityResponse;
import com.example.demo.model.CrawlerSourceStatus;
import java.io.IOException;
import java.net.URI;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.springframework.stereotype.Service;

@Service
public class ActivityCrawlerService {

    private static final String USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) "
            + "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/125.0 Safari/537.36";

    private static final List<String> SCENIC_NAMES = List.of(
            "\u5FFB\u5DDE\u53E4\u57CE",
            "\u79C0\u5BB9\u53E4\u57CE",
            "\u5C71\u897F\u5FFB\u5DDE\u53E4\u57CE"
    );

    private static final List<String> ACTIVITY_WORDS = List.of(
            "\u6D3B\u52A8",
            "\u6F14\u51FA",
            "\u975E\u9057",
            "\u591C\u6E38",
            "\u6587\u65C5",
            "\u8282",
            "\u706F\u4F1A",
            "\u6253\u94C1\u82B1",
            "\u5E99\u4F1A",
            "\u60E0\u6C11",
            "\u542F\u52A8",
            "\u620F"
    );

    private static final List<String> BLOCKED_RESULT_HOSTS = List.of(
            "baike.baidu.com",
            "baidu.com",
            "zhihu.com",
            "weixin.sogou.com",
            "www.bing.com",
            "cn.bing.com",
            "bing.com"
    );

    private static final int MAX_DETAIL_LINKS_PER_PAGE = 25;

    private final ActivityCrawlerProperties properties;
    private ActivityResponse cachedResponse;
    private OffsetDateTime cachedAt;

    public ActivityCrawlerService(ActivityCrawlerProperties properties) {
        this.properties = properties;
    }

    public synchronized ActivityResponse fetchActivities(boolean refresh) {
        OffsetDateTime now = OffsetDateTime.now();
        if (!refresh && cachedResponse != null && cachedAt != null
                && Duration.between(cachedAt, now).getSeconds() < properties.getCacheSeconds()) {
            return cachedResponse;
        }

        Map<String, ScoredActivity> itemsByUrl = new LinkedHashMap<>();
        List<CrawlerSourceStatus> statuses = new ArrayList<>();
        List<String> sources = properties.getSources();
        for (String source : sources) {
            SourceResult result = crawlSource(source, itemsByUrl);
            statuses.add(new CrawlerSourceStatus(source, result.success(), result.candidates(), result.matched(), result.message()));
        }

        List<ActivityItem> items = itemsByUrl.values().stream()
                .sorted(Comparator.comparingInt(ScoredActivity::score).reversed())
                .map(ScoredActivity::item)
                .filter(item -> !isLikelyIndexPage(item.url()))
                .collect(
                        LinkedHashMap<String, ActivityItem>::new,
                        (map, item) -> map.putIfAbsent(normalizeTitleKey(item.title()), item),
                        LinkedHashMap::putAll
                )
                .values()
                .stream()
                .limit(properties.getMaxItems())
                .toList();
        String message = items.isEmpty()
                ? "\u6682\u672A\u6293\u53D6\u5230\u53EF\u786E\u8BA4\u7684\u5FFB\u5DDE\u53E4\u57CE\u6D3B\u52A8\uFF1B\u5FAE\u4FE1\u641C\u7D22\u53EF\u80FD\u89E6\u53D1\u9A8C\u8BC1\u7801\uFF0C\u5176\u4ED6\u6765\u6E90\u4E5F\u672A\u547D\u4E2D\u3002"
                : "\u5DF2\u6293\u53D6\u5230\u7ECF\u5173\u952E\u8BCD\u786E\u8BA4\u7684\u5FFB\u5DDE\u53E4\u57CE\u6D3B\u52A8\u3002";
        ActivityResponse response = new ActivityResponse("\u5FFB\u5DDE\u53E4\u57CE", now, sources, items, statuses, message);
        cachedResponse = response;
        cachedAt = now;
        return response;
    }

    private SourceResult crawlSource(String source, Map<String, ScoredActivity> itemsByUrl) {
        try {
            Document document = requestDocument(source);
            int before = itemsByUrl.size();
            int candidates;
            String message = "ok";

            if (isSogouWechatSource(source)) {
                if (looksLikeAntiSpider(document)) {
                    return new SourceResult(true, 0, 0, "\u641C\u72D7\u5FAE\u4FE1\u8FD4\u56DE\u9A8C\u8BC1\u9875");
                }
                candidates = countSogouWechatCandidates(document);
                message = "\u4EC5\u7528\u4E8E\u8BCA\u65AD\uFF0C\u4E0D\u5C55\u793A\u641C\u72D7\u4E2D\u8F6C\u94FE\u63A5";
            } else if (isRssSource(source, document)) {
                candidates = collectFromRss(document, source, itemsByUrl);
            } else {
                candidates = collectFromHtml(document, source, itemsByUrl);
                addCurrentPageIfMatched(document, source, itemsByUrl);
                candidates += collectDetailPagesFromIndex(document, source, itemsByUrl);
            }

            return new SourceResult(true, candidates, itemsByUrl.size() - before, message);
        } catch (IOException ex) {
            return new SourceResult(false, 0, 0, ex.getClass().getSimpleName());
        }
    }

    private Document requestDocument(String source) throws IOException {
        return Jsoup.connect(source)
                .userAgent(USER_AGENT)
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .header("Accept-Language", "zh-CN,zh;q=0.9")
                .referrer("https://www.bing.com/")
                .timeout(properties.getTimeoutMillis())
                .followRedirects(true)
                .get();
    }

    private int countSogouWechatCandidates(Document document) {
        return document.select("ul.news-list li").size();
    }

    private int collectFromRss(Document document, String source, Map<String, ScoredActivity> itemsByUrl) {
        int candidates = 0;
        for (Element item : document.select("item")) {
            candidates++;
            String title = item.selectFirst("title") != null ? item.selectFirst("title").text() : "";
            String summary = item.selectFirst("description") != null ? Jsoup.parse(item.selectFirst("description").text()).text() : "";
            String link = item.selectFirst("link") != null ? item.selectFirst("link").text() : source;
            String url = absolutize(source, link);
            if (isBlockedResult(url)) {
                continue;
            }
            String publishedAt = item.selectFirst("pubDate") != null ? item.selectFirst("pubDate").text() : "";
            if (isStalePublishedAt(publishedAt)) {
                continue;
            }
            title = improveSearchResultTitle(title, summary);
            int baseScore = isWechatArticle(url) ? 45 : 25;
            addIfMatched(title, summary, url, sourceName(url), publishedAt, title + " " + summary, baseScore, itemsByUrl);
            enrichCandidatePage(url, title, summary, publishedAt, baseScore + 15, itemsByUrl);
            if (isLikelyIndexPage(url)) {
                enrichIndexPage(url, itemsByUrl);
            }
        }
        return candidates;
    }

    private int collectFromHtml(Document document, String source, Map<String, ScoredActivity> itemsByUrl) {
        int candidates = 0;
        for (Element link : document.select("a[href]")) {
            String url = link.absUrl("href");
            if (url.isBlank() || isBlockedResult(url)) {
                continue;
            }
            candidates++;
            String title = link.text().trim();
            String summary = firstNonBlank(
                    link.attr("title"),
                    link.parent() != null ? link.parent().text() : "",
                    document.title()
            );
            addIfMatched(title, summary, url, sourceName(source), "", title + " " + summary, 10, itemsByUrl);
        }
        return candidates;
    }

    private void enrichCandidatePage(
            String url,
            String fallbackTitle,
            String fallbackSummary,
            String publishedAt,
            int baseScore,
            Map<String, ScoredActivity> itemsByUrl
    ) {
        try {
            Document page = requestDocument(url);
            String title = firstNonBlank(
                    page.selectFirst("h1") != null ? page.selectFirst("h1").text() : "",
                    page.title(),
                    fallbackTitle
            );
            String summary = firstNonBlank(
                    page.selectFirst("meta[name=description]") != null ? page.selectFirst("meta[name=description]").attr("content") : "",
                    page.selectFirst("article") != null ? page.selectFirst("article").text() : "",
                    page.body() != null ? page.body().text() : "",
                    fallbackSummary
            );
            addIfMatched(title, trimSummary(summary), url, sourceName(url), publishedAt, title + " " + summary, baseScore, itemsByUrl);
        } catch (IOException ignored) {
            // Search-result snippets are still useful if the target page cannot be opened.
        }
    }

    private void enrichIndexPage(String url, Map<String, ScoredActivity> itemsByUrl) {
        try {
            Document page = requestDocument(url);
            collectDetailPagesFromIndex(page, url, itemsByUrl);
        } catch (IOException ignored) {
            // Ignore index-page expansion failures; the search snippet may still be useful.
        }
    }

    private int collectDetailPagesFromIndex(Document document, String source, Map<String, ScoredActivity> itemsByUrl) {
        int candidates = 0;
        for (Element link : document.select("a[href]")) {
            String url = firstNonBlank(link.absUrl("href"), absolutize(source, link.attr("href")));
            if (!isLikelyDetailUrl(url) || isBlockedResult(url)) {
                continue;
            }
            candidates++;
            String title = clean(link.text());
            String summary = firstNonBlank(
                    link.attr("title"),
                    link.parent() != null ? link.parent().text() : "",
                    title
            );
            addIfMatched(title, summary, url, sourceName(url), "", title + " " + summary, 20, itemsByUrl);
            enrichCandidatePage(url, title, summary, "", 45, itemsByUrl);
            if (candidates >= MAX_DETAIL_LINKS_PER_PAGE) {
                break;
            }
        }
        return candidates;
    }

    private void addCurrentPageIfMatched(Document document, String source, Map<String, ScoredActivity> itemsByUrl) {
        if (isLikelyIndexPage(source)) {
            return;
        }
        String title = firstNonBlank(
                document.selectFirst("h1") != null ? document.selectFirst("h1").text() : "",
                document.title()
        );
        String summary = firstNonBlank(
                document.selectFirst("meta[name=description]") != null ? document.selectFirst("meta[name=description]").attr("content") : "",
                document.body() != null ? document.body().text() : ""
        );
        addIfMatched(title, trimSummary(summary), source, sourceName(source), "", title + " " + summary, 30, itemsByUrl);
    }

    private void addIfMatched(
            String title,
            String summary,
            String url,
            String source,
            String publishedAt,
            String searchableText,
            int baseScore,
            Map<String, ScoredActivity> itemsByUrl
    ) {
        String normalizedSummary = trimSummary(summary);
        String normalizedTitle = clean(improveSearchResultTitle(title, normalizedSummary));
        if (!isDirectReadableUrl(url)) {
            return;
        }
        if (normalizedTitle.length() < 4) {
            return;
        }
        if (isGenericTitle(normalizedTitle)) {
            return;
        }

        String text = clean(searchableText);
        if (containsStaleYear(text)) {
            return;
        }
        boolean scenicMatched = containsAny(text, SCENIC_NAMES);
        boolean activityMatched = containsAny(text, ACTIVITY_WORDS);
        if (!scenicMatched || !activityMatched) {
            return;
        }

        List<String> matchedKeywords = matchedKeywords(text);
        int score = baseScore + matchedKeywords.size() * 5;
        if (isWechatArticle(url)) {
            score += 20;
        }
        if (containsAny(text, List.of("\u6700\u65B0", "\u4ECA\u65E5", "\u672C\u5468", "\u4E94\u4E00", "\u7AEF\u5348", "2026"))) {
            score += 10;
        }

        String key = firstNonBlank(url, normalizedTitle);
        String titleKey = normalizeTitleKey(normalizedTitle);
        String existingIndexKey = null;
        for (Map.Entry<String, ScoredActivity> entry : itemsByUrl.entrySet()) {
            if (normalizeTitleKey(entry.getValue().item().title()).equals(titleKey)
                    && isLikelyIndexPage(entry.getValue().item().url())
                    && !isLikelyIndexPage(url)) {
                existingIndexKey = entry.getKey();
                break;
            }
        }
        if (existingIndexKey != null) {
            itemsByUrl.remove(existingIndexKey);
        }
        ScoredActivity next = new ScoredActivity(new ActivityItem(
                normalizedTitle,
                normalizedSummary,
                key,
                source,
                publishedAt,
                matchedKeywords
        ), score);
        ScoredActivity previous = itemsByUrl.get(key);
        if (previous == null || next.score() > previous.score()) {
            itemsByUrl.put(key, next);
        }
    }

    private List<String> matchedKeywords(String text) {
        String lowerText = text.toLowerCase(Locale.ROOT);
        return properties.getKeywords().stream()
                .filter(Objects::nonNull)
                .filter(keyword -> lowerText.contains(keyword.toLowerCase(Locale.ROOT)))
                .distinct()
                .toList();
    }

    private boolean containsAny(String text, List<String> candidates) {
        String lowerText = text.toLowerCase(Locale.ROOT);
        return candidates.stream()
                .filter(Objects::nonNull)
                .map(candidate -> candidate.toLowerCase(Locale.ROOT))
                .anyMatch(lowerText::contains);
    }

    private boolean looksLikeAntiSpider(Document document) {
        String text = document.text().toLowerCase(Locale.ROOT);
        return text.contains("antispider")
                || text.contains("\u9A8C\u8BC1")
                || document.select("script[src*=antispider], .verify-box, #seccodeInput").size() > 0;
    }

    private boolean isSogouWechatSource(String source) {
        return source.toLowerCase(Locale.ROOT).contains("weixin.sogou.com");
    }

    private boolean isRssSource(String source, Document document) {
        return source.toLowerCase(Locale.ROOT).contains("format=rss")
                || !document.select("rss, channel, item").isEmpty();
    }

    private boolean isWechatArticle(String url) {
        return url.toLowerCase(Locale.ROOT).contains("mp.weixin.qq.com");
    }

    private boolean isDirectReadableUrl(String url) {
        if (url == null || url.isBlank()) {
            return false;
        }
        String lowerUrl = url.toLowerCase(Locale.ROOT);
        if (lowerUrl.contains("weixin.sogou.com/link")
                || lowerUrl.contains("weixin.sogou.com/weixin")
                || lowerUrl.contains("/search?")
                || lowerUrl.contains("passport")
                || lowerUrl.contains("verify")) {
            return false;
        }
        return lowerUrl.startsWith("http://") || lowerUrl.startsWith("https://");
    }

    private boolean isLikelyIndexPage(String url) {
        String lowerUrl = url.toLowerCase(Locale.ROOT);
        return lowerUrl.endsWith(".gov.cn/")
                || lowerUrl.endsWith(".com/")
                || lowerUrl.endsWith(".cn/")
                || lowerUrl.endsWith("/index.html")
                || lowerUrl.endsWith("/index_4759.html")
                || lowerUrl.matches("https?://[^/]+/?");
    }

    private String normalizeTitleKey(String title) {
        return clean(title)
                .replaceAll("[\\p{Punct}\\s]+", "")
                .toLowerCase(Locale.ROOT);
    }

    private boolean isLikelyDetailUrl(String url) {
        String lowerUrl = url.toLowerCase(Locale.ROOT);
        return isDirectReadableUrl(url)
                && (lowerUrl.endsWith(".shtml")
                || lowerUrl.endsWith(".html")
                || lowerUrl.contains("/20")
                || lowerUrl.contains("newsdetail")
                || lowerUrl.contains("/info/"));
    }

    private boolean isBlockedResult(String url) {
        String host = sourceName(url).toLowerCase(Locale.ROOT);
        return BLOCKED_RESULT_HOSTS.stream().anyMatch(host::contains);
    }

    private String improveSearchResultTitle(String title, String summary) {
        if (!isGenericTitle(title)) {
            return title;
        }

        String[] parts = clean(summary).split("[\\u3002\\uFF1B;\\uFF0C,\\s]{1,}");
        for (String part : parts) {
            String candidate = clean(part);
            if (candidate.length() >= 8
                    && containsAny(candidate, SCENIC_NAMES)
                    && containsAny(candidate, ACTIVITY_WORDS)) {
                return candidate;
            }
        }
        return title;
    }

    private boolean isGenericTitle(String title) {
        String cleaned = clean(title);
        return cleaned.contains("\u767E\u5EA6\u767E\u79D1")
                || cleaned.contains("\u95E8\u6237\u7F51\u7AD9")
                || cleaned.contains("\u4EBA\u6C11\u653F\u5E9C")
                || cleaned.contains("\u65B0\u95FB")
                || cleaned.length() < 8;
    }

    private boolean isStalePublishedAt(String publishedAt) {
        return publishedAt != null
                && (publishedAt.contains("2024") || publishedAt.contains("2023") || publishedAt.contains("2022"));
    }

    private boolean containsStaleYear(String text) {
        return text.contains("2019")
                || text.contains("2020")
                || text.contains("2021")
                || text.contains("2022")
                || text.contains("2023")
                || text.contains("2024");
    }

    private String absolutize(String source, String link) {
        if (link == null || link.isBlank()) {
            return source;
        }
        try {
            return URI.create(source).resolve(link).toString();
        } catch (IllegalArgumentException ex) {
            return link;
        }
    }

    private String sourceName(String url) {
        try {
            String host = URI.create(url).getHost();
            return host == null ? url : host;
        } catch (IllegalArgumentException ex) {
            return url;
        }
    }

    private String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return "";
    }

    private String clean(String value) {
        return value == null ? "" : value.replaceAll("\\s+", " ").trim();
    }

    private String trimSummary(String value) {
        String cleaned = clean(value);
        return cleaned.length() > 220 ? cleaned.substring(0, 220) + "..." : cleaned;
    }

    private record SourceResult(boolean success, int candidates, int matched, String message) {
    }

    private record ScoredActivity(ActivityItem item, int score) {
    }
}
