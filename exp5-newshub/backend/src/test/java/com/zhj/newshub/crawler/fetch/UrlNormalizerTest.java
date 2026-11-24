package com.zhj.newshub.crawler.fetch;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class UrlNormalizerTest {

    @Test
    void resolvesRelativeUrlAndRemovesFragment() {
        String url = UrlNormalizer.resolve("https://www.cqu.edu.cn/zdxw/jdxw.htm",
                "../info/1101/69531.htm#top");
        assertThat(url).isEqualTo("https://www.cqu.edu.cn/info/1101/69531.htm");
    }

    @Test
    void removesDefaultPortsAndNormalizesHostCase() {
        assertThat(UrlNormalizer.normalize("HTTPS://WWW.CQU.EDU.CN:443/a?x=1"))
                .isEqualTo("https://www.cqu.edu.cn/a?x=1");
        assertThat(UrlNormalizer.normalize("http://www.cqu.edu.cn:80"))
                .isEqualTo("http://www.cqu.edu.cn/");
    }

    @Test
    void rejectsNonHttpLinks() {
        assertThat(UrlNormalizer.resolve("https://www.cqu.edu.cn/", "javascript:void(0)")).isNull();
        assertThat(UrlNormalizer.resolve("https://www.cqu.edu.cn/", "mailto:a@b.com")).isNull();
        assertThat(UrlNormalizer.resolve("https://www.cqu.edu.cn/", "#anchor")).isNull();
    }

    @Test
    void md5IsStableAnd32Chars() {
        String first = UrlNormalizer.md5("https://www.cqu.edu.cn/info/1101/69531.htm");
        String second = UrlNormalizer.md5("https://www.cqu.edu.cn/info/1101/69531.htm");
        assertThat(first).hasSize(32).isEqualTo(second);
        assertThat(first).matches("[0-9a-f]{32}");
    }
}
