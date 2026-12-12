package com.zhj.cloud.notify;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

/**
 * @brief 通知服务启动类
 *
 * <p>职责：站内消息落库、未读数统计、按 eventId 幂等消费业务事件
 * （订单创建/支付/发货/收货/超时取消、议价结果、评价）。
 *
 * <p>它是整个系统里唯一"只被调用、不主动调用别人"的服务：
 * 上游把通知意图写进自己库里的 outbox，由投递任务推过来。
 * 所以这里不需要 Feign 客户端，依赖方向天然单向。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@SpringBootApplication
@EnableDiscoveryClient
@MapperScan("com.zhj.cloud.notify.mapper")
public class NotifyApplication {

    public static void main(String[] args) {
        SpringApplication.run(NotifyApplication.class, args);
    }
}
