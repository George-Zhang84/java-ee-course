package com.zhj.newshub.crawler.fetch;

import com.sun.net.httpserver.HttpServer;
import com.zhj.newshub.config.NewsHubProperties;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class HttpPageFetcherRedirectTest {

    private HttpServer server;
    private UrlSafetyValidator validator;
    private HttpPageFetcher fetcher;
    private String base;

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/start", exchange -> {
            exchange.getResponseHeaders().add("Location", "/target");
            exchange.sendResponseHeaders(302, -1);
            exchange.close();
        });
        server.createContext("/target", exchange -> {
            byte[] body = "<html><body>redirected</body></html>".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "text/html; charset=UTF-8");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        base = "http://127.0.0.1:" + server.getAddress().getPort();
        validator = mock(UrlSafetyValidator.class);
        NewsHubProperties properties = new NewsHubProperties();
        properties.getCrawl().setUserAgent("NewsHubTest/1.0");
        properties.getCrawl().setConnectTimeoutMs(2000);
        properties.getCrawl().setReadTimeoutMs(2000);
        fetcher = new HttpPageFetcher(properties, validator);
    }

    @AfterEach
    void tearDown() {
        server.stop(0);
    }

    @Test
    void followsRedirectAndValidatesEachHop() throws Exception {
        doNothing().when(validator).validate(anyString());

        FetchResult result = fetcher.fetchPage(base + "/start", "UTF-8");

        assertThat(result.body()).contains("redirected");
        assertThat(result.finalUrl()).endsWith("/target");
        verify(validator).validate(base + "/start");
        verify(validator).validate(base + "/target");
    }

    @Test
    void rejectsRedirectTargetWhenValidatorBlocksIt() throws Exception {
        doNothing().when(validator).validate(base + "/start");
        doThrow(new FetchException("blocked target", 0, false))
                .when(validator).validate(base + "/target");

        assertThatThrownBy(() -> fetcher.fetchPage(base + "/start", "UTF-8"))
                .isInstanceOf(FetchException.class)
                .hasMessageContaining("blocked target");
    }
}
