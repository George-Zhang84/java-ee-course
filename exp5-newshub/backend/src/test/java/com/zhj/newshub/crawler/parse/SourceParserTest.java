package com.zhj.newshub.crawler.parse;

import com.zhj.newshub.crawler.fetch.UrlNormalizer;
import com.zhj.newshub.entity.NewsSource;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SourceParserTest {

    private final SourceParser parser = new SourceParser();

    @Test
    void parsesListAndFiltersExternalLinks() {
        String html = """
                <html><head><title>焦点新闻-重庆大学</title></head><body>
                <ul class="jl-list1">
                  <li><a href="../info/1101/69531.htm" class="con">
                    <div class="date"><span>2026-10-26</span></div>
                    <div class="tit" title="中央巡视组动员会">中央巡视组动员会</div>
                  </a></li>
                  <li><a href="../info/1101/69331.htm" class="con">
                    <div class="date"><span>2026.10.16</span></div>
                    <div class="tit">科学技术奖揭晓</div>
                  </a></li>
                  <li><a href="https://zjg.cqu.edu.cn" class="con">
                    <div class="date"><span>2026.04.15</span></div>
                    <div class="tit">外链专题</div>
                  </a></li>
                </ul>
                <div class="pagebar">
                  <span class="p_t">共152条</span>
                  <span class="p_next"><a href="jdxw/10.htm">下页</a></span>
                </div>
                </body></html>
                """;

        ListPageResult result = parser.parseList(source(), html,
                "https://www.cqu.edu.cn/zdxw/jdxw.htm", 1);

        assertThat(result.getPageTitle()).isEqualTo("焦点新闻-重庆大学");
        assertThat(result.getTotalText()).isEqualTo("共152条");
        assertThat(result.getItems()).hasSize(2);
        assertThat(result.getItems().get(0).getTitle()).isEqualTo("中央巡视组动员会");
        assertThat(result.getItems().get(0).getUrl()).isEqualTo("https://www.cqu.edu.cn/info/1101/69531.htm");
        assertThat(result.getItems().get(0).getPublishTime())
                .isEqualTo(LocalDateTime.of(2026, 10, 26, 0, 0));
        assertThat(result.getNextPageUrl()).isEqualTo("https://www.cqu.edu.cn/zdxw/jdxw/10.htm");
    }

    @Test
    void parsesArticleAndSanitizesXss() throws Exception {
        String html = """
                <html><head><title>测试标题-重庆大学</title></head><body>
                <h1 class="tit">测试标题</h1>
                <div class="info"><span>2026.10.26</span></div>
                <div id="vsb_content"><div class="v_news_content">
                  <p>这是正文的第一段内容，用于验证解析与清洗。</p>
                  <script>alert('xss')</script>
                  <p><img data-src="/__local/test.jpg" src="/placeholder.gif" onerror="alert(1)"></p>
                  <p>来源：重庆日报</p>
                </div></div>
                </body></html>
                """;

        ArticleResult result = parser.parseArticle(source(), html,
                "https://www.cqu.edu.cn/info/1101/69531.htm");

        assertThat(result.getTitle()).isEqualTo("测试标题");
        assertThat(result.getPublishTime()).isEqualTo(LocalDateTime.of(2026, 10, 26, 0, 0));
        assertThat(result.getContentHtml()).doesNotContain("<script", "onerror");
        assertThat(result.getContentHtml()).contains("/__local/test.jpg");
        assertThat(result.getImages()).containsExactly("https://www.cqu.edu.cn/__local/test.jpg");
        assertThat(result.getOrigin()).isEqualTo("重庆日报");
        assertThat(result.getWordCount()).isPositive();
        assertThat(result.getContentHash()).hasSize(32);
    }

    @Test
    void failsWhenContentSelectorMisses() {
        NewsSource source = source();
        source.setContentSelector("#not-exists");
        assertThatThrownBy(() -> parser.parseArticle(source,
                "<html><body><h1 class='tit'>x</h1></body></html>",
                "https://www.cqu.edu.cn/info/1/2.htm"))
                .isInstanceOf(CrawlParseException.class)
                .hasMessageContaining("正文选择器");
    }

    @Test
    void resolvesPageUrlTemplateWhenNoNextLink() {
        NewsSource source = source();
        source.setNextPageSelector(".not-exists");
        source.setPageUrlTemplate("https://www.cqu.edu.cn/list/{page}.htm");
        String html = "<html><body><ul class='jl-list1'><li><a href='/info/1/2.htm' class='con'>标题</a></li></ul></body></html>";

        ListPageResult result = parser.parseList(source, html,
                "https://www.cqu.edu.cn/list/1.htm", 1);

        assertThat(result.getNextPageUrl()).isEqualTo("https://www.cqu.edu.cn/list/2.htm");
        assertThat(UrlNormalizer.isHttp(result.getNextPageUrl())).isTrue();
    }

    private NewsSource source() {
        NewsSource source = new NewsSource();
        source.setListUrl("https://www.cqu.edu.cn/zdxw/jdxw.htm");
        source.setCharset("UTF-8");
        source.setListItemSelector("ul.jl-list1 > li");
        source.setTitleSelector(".tit");
        source.setLinkSelector("a.con");
        source.setDateSelector(".date span:first-child");
        source.setArticleUrlRegex("^https?://www[.]cqu[.]edu[.]cn/info/[0-9]+/[0-9]+[.]htm$");
        source.setNextPageSelector(".pagebar .p_next a");
        source.setPageUrlTemplate(null);
        source.setDatePattern("yyyy.MM.dd");
        source.setContentSelector("#vsb_content");
        source.setContentTitleSelector("h1.tit");
        source.setContentDateSelector(".info span:first-child");
        source.setContentSourceRegex("来源[：:]([^ ，。；]{1,60})");
        return source;
    }
}
