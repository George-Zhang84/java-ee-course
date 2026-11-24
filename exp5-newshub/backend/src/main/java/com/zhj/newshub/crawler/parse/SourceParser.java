package com.zhj.newshub.crawler.parse;

import com.zhj.newshub.crawler.fetch.UrlNormalizer;
import com.zhj.newshub.entity.NewsSource;
import lombok.extern.slf4j.Slf4j;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * 基于 Jsoup 的“配置驱动”解析器：不写死任何站点结构。
 *
 * <p>列表解析负责发现详情 URL 与下一页；详情解析负责标题、日期、正文、
 * 来源、图片，并做 XSS 白名单清洗。站点改版时只需在后台改选择器。
 */
@Slf4j
@Component
public class SourceParser {

    private static final Pattern DATE_PATTERN =
            Pattern.compile("(\\d{4})[./年\\-](\\d{1,2})[./月\\-](\\d{1,2})");
    private static final Pattern AUTHOR_PATTERN =
            Pattern.compile("(?:作者|编辑|通讯员)[：:]\\s*([^\\s，。；]{1,30})");
    private static final Pattern TITLE_TAG_PATTERN =
            Pattern.compile("<title[^>]*>(.*?)</title>", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern MULTI_SPACE = Pattern.compile("\\s+");

    public ListPageResult parseList(NewsSource source, String html, String baseUri, int currentPage) {
        ListPageResult result = new ListPageResult();
        Document doc = Jsoup.parse(html, baseUri);
        result.setPageTitle(extractDocumentTitle(doc, html));

        Element total = doc.selectFirst(".pagebar .p_t");
        if (total != null) {
            result.setTotalText(total.text().trim());
        }

        Elements items = doc.select(source.getListItemSelector());
        if (items.isEmpty()) {
            result.getWarnings().add("列表项选择器未匹配到内容: " + source.getListItemSelector());
        }

        Pattern urlFilter = compileFilter(source.getArticleUrlRegex(), result.getWarnings());
        Set<String> seen = new HashSet<>();
        for (Element item : items) {
            Element link = selectFirst(item, source.getLinkSelector());
            if (link == null) {
                link = item.selectFirst("a[href]");
            }
            if (link == null) {
                continue;
            }
            String resolved = normalizeLink(link, baseUri);
            if (resolved == null) {
                continue;
            }
            if (urlFilter != null && !urlFilter.matcher(resolved).matches()) {
                continue;
            }
            String md5 = UrlNormalizer.md5(resolved);
            if (!seen.add(md5)) {
                continue;
            }

            ListItem listItem = new ListItem();
            listItem.setUrl(resolved);
            listItem.setTitle(extractTitle(item, link, source.getTitleSelector()));
            listItem.setPublishTime(extractDate(item, source.getDateSelector(), source.getDatePattern()));
            if (source.getSummarySelector() != null && !source.getSummarySelector().isBlank()) {
                Element summary = selectFirst(item, source.getSummarySelector());
                if (summary != null) {
                    listItem.setSummary(summary.text().trim());
                }
            }
            if (listItem.getTitle() == null || listItem.getTitle().isBlank()) {
                continue;
            }
            result.getItems().add(listItem);
        }

        resolveNextPage(source, doc, baseUri, currentPage, result);
        return result;
    }

    public ArticleResult parseArticle(NewsSource source, String html, String baseUri) throws CrawlParseException {
        Document doc = Jsoup.parse(html, baseUri);
        ArticleResult result = new ArticleResult();
        result.setFinalUrl(baseUri);

        Element titleEl = selectFirst(doc, source.getContentTitleSelector());
        String title = titleEl == null ? "" : titleEl.text().trim();
        if (title.isBlank()) {
            title = cleanDocumentTitle(doc.title());
            result.getWarnings().add("详情标题选择器未命中，使用 document.title 兜底");
        }
        if (title.isBlank()) {
            throw new CrawlParseException("无法解析标题，选择器: " + source.getContentTitleSelector());
        }
        result.setTitle(title);

        Element dateEl = selectFirst(doc, source.getContentDateSelector());
        if (dateEl != null) {
            result.setPublishTime(parseDate(dateEl.text(), source.getDatePattern()));
        }
        if (result.getPublishTime() == null) {
            result.getWarnings().add("未解析到发布时间，选择器: " + source.getContentDateSelector());
        }

        Element contentEl = selectFirst(doc, source.getContentSelector());
        if (contentEl == null) {
            throw new CrawlParseException("正文选择器未命中: " + source.getContentSelector());
        }
        Element content = contentEl.clone();
        content.select("script,style,iframe,noscript,form,input,button,svg,canvas,video,audio").remove();

        List<String> images = extractAndFixImages(content, baseUri);
        fixLinks(content, baseUri);

        String cleaned = Jsoup.clean(content.html(), baseUri, buildSafelist());
        String text = Jsoup.parse(cleaned).text();
        if (text == null || text.trim().length() < 10) {
            throw new CrawlParseException("正文内容为空或过短，选择器: " + source.getContentSelector());
        }

        result.setContentHtml(cleaned);
        result.setContentText(text);
        result.setImages(images);
        result.setSummary(buildSummary(text));
        result.setWordCount(countWords(text));
        result.setContentHash(UrlNormalizer.md5(text));
        result.setOrigin(extractByRegex(text, source.getContentSourceRegex()));
        result.setAuthor(extractByRegex(text, AUTHOR_PATTERN.pattern()));
        if (!images.isEmpty()) {
            result.setCoverUrl(images.get(0));
        }

        if (result.getOrigin() == null) {
            result.getWarnings().add("未从正文提取到来源");
        }
        if (images.isEmpty()) {
            result.getWarnings().add("正文没有图片");
        }
        return result;
    }

    /**
     * 只做“测试解析”等场景需要的第一页摘要，不落库。
     */
    public String safeText(String html) {
        return Jsoup.parse(html).text();
    }

    private String extractDocumentTitle(Document doc, String html) {
        String title = doc.title();
        if (title != null && !title.isBlank()) {
            return title.trim();
        }
        Element titleEl = doc.selectFirst("title");
        if (titleEl != null && !titleEl.text().isBlank()) {
            return titleEl.text().trim();
        }
        Matcher matcher = TITLE_TAG_PATTERN.matcher(html);
        if (matcher.find()) {
            String raw = Jsoup.parse(matcher.group(1)).text();
            if (!raw.isBlank()) {
                return raw.trim();
            }
        }
        return "";
    }

    private Element selectFirst(Element root, String selector) {
        if (selector == null || selector.isBlank()) {
            return null;
        }
        try {
            return root.selectFirst(selector);
        } catch (Exception e) {
            log.debug("选择器执行失败: {} -> {}", selector, e.getMessage());
            return null;
        }
    }

    private Pattern compileFilter(String regex, List<String> warnings) {
        if (regex == null || regex.isBlank()) {
            return null;
        }
        try {
            return Pattern.compile(regex);
        } catch (PatternSyntaxException e) {
            warnings.add("详情链接正则不合法，已忽略: " + e.getDescription());
            return null;
        }
    }

    private String normalizeLink(Element link, String baseUri) {
        String absolute = link.absUrl("href");
        if (absolute == null || absolute.isBlank()) {
            absolute = UrlNormalizer.resolve(baseUri, link.attr("href"));
        }
        return UrlNormalizer.normalize(absolute);
    }

    private String extractTitle(Element item, Element link, String titleSelector) {
        Element titleEl = selectFirst(item, titleSelector);
        String title = titleEl == null ? "" : titleEl.text().trim();
        if (title.isBlank()) {
            title = link.attr("title").trim();
        }
        if (title.isBlank()) {
            title = link.text().trim();
        }
        return MULTI_SPACE.matcher(title).replaceAll(" ").trim();
    }

    private LocalDateTime extractDate(Element item, String selector, String pattern) {
        Element dateEl = selectFirst(item, selector);
        if (dateEl == null) {
            return null;
        }
        return parseDate(dateEl.text(), pattern);
    }

    private void resolveNextPage(NewsSource source, Document doc, String baseUri, int currentPage,
                                 ListPageResult result) {
        String nextSelector = source.getNextPageSelector();
        if (nextSelector != null && !nextSelector.isBlank()) {
            Element next = selectFirst(doc, nextSelector);
            if (next != null) {
                String url = normalizeLink(next, baseUri);
                if (url != null && !url.equals(UrlNormalizer.normalize(baseUri))) {
                    result.setNextPageUrl(url);
                    return;
                }
            }
        }
        String template = source.getPageUrlTemplate();
        if (template != null && !template.isBlank()) {
            String next = template.replace("{page}", String.valueOf(currentPage + 1));
            result.setNextPageUrl(UrlNormalizer.normalize(next));
        }
    }

    private LocalDateTime parseDate(String text, String pattern) {
        if (text == null || text.isBlank()) {
            return null;
        }
        Matcher matcher = DATE_PATTERN.matcher(text);
        if (matcher.find()) {
            try {
                return LocalDate.of(Integer.parseInt(matcher.group(1)),
                        Integer.parseInt(matcher.group(2)),
                        Integer.parseInt(matcher.group(3))).atStartOfDay();
            } catch (Exception ignored) {
                // 落到下面的格式解析
            }
        }
        if (pattern != null && !pattern.isBlank()) {
            try {
                DateTimeFormatter formatter = DateTimeFormatter.ofPattern(pattern);
                if (pattern.contains("H") || pattern.contains("m")) {
                    return LocalDateTime.parse(text.trim(), formatter);
                }
                return LocalDate.parse(text.trim(), formatter).atStartOfDay();
            } catch (DateTimeParseException ignored) {
                // 返回 null
            }
        }
        return null;
    }

    private List<String> extractAndFixImages(Element content, String baseUri) {
        List<String> images = new ArrayList<>();
        for (Element img : content.select("img")) {
            String candidate = firstNonBlank(
                    img.attr("data-src"),
                    img.attr("data-original"),
                    img.attr("data-url"),
                    img.attr("orisrc"),
                    img.attr("src"));
            if (candidate == null || candidate.startsWith("data:")) {
                img.remove();
                continue;
            }
            String absolute = UrlNormalizer.resolve(baseUri, candidate);
            if (absolute == null) {
                img.remove();
                continue;
            }
            img.attr("src", absolute);
            img.removeAttr("srcset");
            img.removeAttr("data-src");
            img.removeAttr("data-original");
            img.removeAttr("data-url");
            img.removeAttr("orisrc");
            img.removeAttr("vurl");
            img.removeAttr("vsbhref");
            img.removeAttr("vheight");
            img.removeAttr("vwidth");
            img.removeAttr("loading");
            if (images.stream().noneMatch(absolute::equals)) {
                images.add(absolute);
            }
        }
        return images;
    }

    private void fixLinks(Element content, String baseUri) {
        for (Element a : content.select("a[href]")) {
            String absolute = UrlNormalizer.resolve(baseUri, a.attr("href"));
            if (absolute == null) {
                a.removeAttr("href");
            } else {
                a.attr("href", absolute);
                a.attr("rel", "noopener noreferrer");
                a.attr("target", "_blank");
            }
            a.removeAttr("onclick");
        }
    }

    private org.jsoup.safety.Safelist buildSafelist() {
        return org.jsoup.safety.Safelist.relaxed()
                .addTags("figure", "figcaption", "table", "thead", "tbody", "tfoot", "tr", "td", "th", "caption")
                .addAttributes("img", "src", "alt", "title", "width", "height")
                .addAttributes("a", "href", "title", "target", "rel")
                .addAttributes("td", "colspan", "rowspan")
                .addAttributes("th", "colspan", "rowspan")
                .addProtocols("img", "src", "http", "https")
                .addProtocols("a", "href", "http", "https", "mailto");
    }

    private String buildSummary(String text) {
        String normalized = MULTI_SPACE.matcher(text).replaceAll(" ").trim();
        if (normalized.length() <= 140) {
            return normalized;
        }
        return normalized.substring(0, 140) + "…";
    }

    private int countWords(String text) {
        int count = 0;
        for (int i = 0; i < text.length(); ) {
            int cp = text.codePointAt(i);
            if (Character.isLetterOrDigit(cp)) {
                count++;
            }
            i += Character.charCount(cp);
        }
        return count;
    }

    private String extractByRegex(String text, String regex) {
        if (regex == null || regex.isBlank()) {
            return null;
        }
        try {
            Matcher matcher = Pattern.compile(regex).matcher(text);
            if (matcher.find()) {
                String value = matcher.groupCount() >= 1 ? matcher.group(1) : matcher.group();
                if (value != null) {
                    value = value.trim();
                    return value.isEmpty() ? null : (value.length() > 100 ? value.substring(0, 100) : value);
                }
            }
        } catch (PatternSyntaxException e) {
            log.debug("来源正则不合法: {}", e.getDescription());
        }
        return null;
    }

    private String cleanDocumentTitle(String title) {
        if (title == null) {
            return "";
        }
        String cleaned = title.replaceAll("[-_|—]+\\s*(重庆大学|重大新闻|新闻中心).*$", "").trim();
        return MULTI_SPACE.matcher(cleaned).replaceAll(" ");
    }

    private String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value.trim();
            }
        }
        return null;
    }
}
