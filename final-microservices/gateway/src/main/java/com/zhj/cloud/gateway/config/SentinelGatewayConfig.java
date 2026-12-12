package com.zhj.cloud.gateway.config;

import com.alibaba.csp.sentinel.adapter.gateway.common.SentinelGatewayConstants;
import com.alibaba.csp.sentinel.adapter.gateway.common.rule.GatewayFlowRule;
import com.alibaba.csp.sentinel.adapter.gateway.common.rule.GatewayParamFlowItem;
import com.alibaba.csp.sentinel.adapter.gateway.common.rule.GatewayRuleManager;
import com.alibaba.csp.sentinel.adapter.gateway.sc.callback.GatewayCallbackManager;
import com.alibaba.csp.sentinel.adapter.spring.webflux.callback.WebFluxCallbackManager;
import com.zhj.cloud.common.result.Result;
import com.zhj.cloud.common.result.ResultCode;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.server.ServerResponse;

import java.util.HashSet;
import java.util.Set;

/**
 * @brief 网关限流配置（Sentinel）
 *
 * 以<b>路由 id</b> 为资源名做 QPS 限流，被限流的请求返回 HTTP 429 + 业务码 1005，
 * 前端能直接提示"操作过于频繁"，而不是一个看不懂的空白页。
 *
 * <p>为什么用代码内置规则而不是 dashboard：B1 阶段要的是"能演示、可复现、不依赖额外进程"；
 * 规则写死在代码里，任何人 `git clone` 后启动即生效。B9 部署阶段再把 dashboard 作为可选组件接上，
 * 报告中会对比"内置规则 vs 动态规则持久化到 Nacos"两种做法。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Configuration
public class SentinelGatewayConfig {

    private static final Logger log = LoggerFactory.getLogger(SentinelGatewayConfig.class);

    /** @brief 认证路由限流阈值（每个客户端 IP 的 QPS），故意设小，便于演示与回归 */
    private static final int AUTH_QPS = 5;

    /** @brief 商品浏览路由限流阈值（QPS） */
    private static final int PRODUCT_QPS = 30;

    /**
     * @brief 初始化限流规则与被限流响应
     */
    @PostConstruct
    public void init() {
        Set<GatewayFlowRule> rules = new HashSet<>();
        // 认证路由按客户端 IP 分别计数：全局阈值会让一个刷接口的客户端把所有人都挡在登录页外。
        // 取的是 TCP 对端地址；经 nginx 转发时所有请求同一来源，退化为全局阈值，应在 nginx 层另行限流。
        rules.add(new GatewayFlowRule("auth").setCount(AUTH_QPS).setIntervalSec(1)
                .setParamItem(new GatewayParamFlowItem()
                        .setParseStrategy(SentinelGatewayConstants.PARAM_PARSE_STRATEGY_CLIENT_IP)));
        rules.add(new GatewayFlowRule("product").setCount(PRODUCT_QPS).setIntervalSec(1));
        GatewayRuleManager.loadRules(rules);

        GatewayCallbackManager.setBlockHandler((exchange, throwable) -> {
            log.warn("网关限流触发 path={}", exchange.getRequest().getURI().getPath());
            return ServerResponse.status(HttpStatus.TOO_MANY_REQUESTS)
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(Result.<Void>fail(ResultCode.TOO_MANY_REQUESTS)
                            .withTraceId(exchange.getRequest().getHeaders().getFirst("X-Trace-Id")));
        });

        // 兜底：网关内部（非路由）触发的限流也返回统一结构
        WebFluxCallbackManager.setBlockHandler((exchange, throwable) ->
                ServerResponse.status(HttpStatus.TOO_MANY_REQUESTS)
                        .contentType(MediaType.APPLICATION_JSON)
                        .bodyValue(Result.<Void>fail(ResultCode.TOO_MANY_REQUESTS)));

        log.info("Sentinel 网关限流规则已加载：auth={}qps/IP, product={}qps", AUTH_QPS, PRODUCT_QPS);
    }
}
