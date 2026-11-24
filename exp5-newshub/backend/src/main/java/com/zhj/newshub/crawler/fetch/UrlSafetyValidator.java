package com.zhj.newshub.crawler.fetch;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.zhj.newshub.config.NewsHubProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.net.InetAddress;
import java.net.URI;
import java.time.Duration;

/**
 * 抓取目标安全校验，防 SSRF。
 *
 * <p>新闻源是管理员可配置的 URL，如果不加限制，攻击者可以把 listUrl 改成
 * {@code http://127.0.0.1:8080/actuator} 或云厂商 metadata 地址，让服务端
 * 去访问内网。这里默认只允许公网 http(s)，如需抓校内私有站点可显式打开
 * {@code newshub.crawl.allow-private-hosts}。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class UrlSafetyValidator {

    private final NewsHubProperties properties;
    private final Cache<String, Boolean> hostCache = Caffeine.newBuilder()
            .expireAfterWrite(Duration.ofMinutes(10))
            .maximumSize(2000)
            .build();

    public void validate(String url) throws FetchException {
        URI uri;
        try {
            uri = new URI(url);
        } catch (Exception e) {
            throw new FetchException("非法 URL: " + url, 0, false);
        }
        String scheme = uri.getScheme();
        if (scheme == null || (!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme))) {
            throw new FetchException("只允许抓取 http/https 地址", 0, false);
        }
        if (uri.getUserInfo() != null) {
            throw new FetchException("URL 不允许包含用户信息", 0, false);
        }
        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            throw new FetchException("URL 缺少主机名", 0, false);
        }
        if (properties.getCrawl().isAllowPrivateHosts()) {
            return;
        }
        boolean safe = Boolean.TRUE.equals(hostCache.get(host, this::isPublicHost));
        if (!safe) {
            throw new FetchException("目标地址解析到内网/保留地址，已拒绝访问: " + host, 0, false);
        }
    }

    private boolean isPublicHost(String host) {
        try {
            InetAddress[] addresses = InetAddress.getAllByName(host);
            if (addresses.length == 0) {
                return false;
            }
            for (InetAddress address : addresses) {
                if (address.isAnyLocalAddress()
                        || address.isLoopbackAddress()
                        || address.isLinkLocalAddress()
                        || address.isSiteLocalAddress()
                        || address.isMulticastAddress()
                        || isUniqueLocalIpv6(address)
                        || isCgnat(address)) {
                    log.warn("拒绝内网目标 host={} address={}", host, address.getHostAddress());
                    return false;
                }
            }
            return true;
        } catch (Exception e) {
            log.warn("DNS 解析失败 host={} msg={}", host, e.getMessage());
            return false;
        }
    }

    private boolean isUniqueLocalIpv6(InetAddress address) {
        byte[] bytes = address.getAddress();
        return bytes.length == 16 && (bytes[0] & 0xFE) == 0xFC;
    }

    private boolean isCgnat(InetAddress address) {
        byte[] bytes = address.getAddress();
        return bytes.length == 4 && bytes[0] == 100 && (bytes[1] & 0xC0) == 64;
    }
}
