package com.zhj.newshub.crawler.fetch;

import com.zhj.newshub.config.NewsHubProperties;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UrlSafetyValidatorTest {

    @Test
    void rejectsLoopbackWhenPrivateHostsDisabled() {
        NewsHubProperties properties = new NewsHubProperties();
        properties.getCrawl().setAllowPrivateHosts(false);
        UrlSafetyValidator validator = new UrlSafetyValidator(properties);

        assertThatThrownBy(() -> validator.validate("http://127.0.0.1:8080/actuator"))
                .isInstanceOf(FetchException.class)
                .hasMessageContaining("内网");
        assertThatThrownBy(() -> validator.validate("http://localhost:3306"))
                .isInstanceOf(FetchException.class);
    }

    @Test
    void allowsPrivateWhenExplicitlyConfigured() {
        NewsHubProperties properties = new NewsHubProperties();
        properties.getCrawl().setAllowPrivateHosts(true);
        UrlSafetyValidator validator = new UrlSafetyValidator(properties);

        assertThatCode(() -> validator.validate("http://127.0.0.1:8080/")).doesNotThrowAnyException();
    }

    @Test
    void rejectsNonHttpSchemes() {
        NewsHubProperties properties = new NewsHubProperties();
        UrlSafetyValidator validator = new UrlSafetyValidator(properties);
        assertThatThrownBy(() -> validator.validate("file:///etc/passwd"))
                .isInstanceOf(FetchException.class)
                .hasMessageContaining("http/https");
    }
}
