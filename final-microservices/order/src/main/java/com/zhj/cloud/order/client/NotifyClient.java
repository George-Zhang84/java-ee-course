package com.zhj.cloud.order.client;

import com.zhj.cloud.common.result.Result;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.Map;

/**
 * @brief 通知服务 Feign 客户端
 *
 * <p>由 {@code OutboxRelayTask} 调用：只有本地消息表投递成功，业务才算"通知到位"。
 * 接口是幂等的（消费端按 eventId 去重），所以重投不会产生重复消息。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@FeignClient(name = "trade-notify")
public interface NotifyClient {

    /**
     * @brief 投递一条站内消息
     * @param command 消息体
     * @return 投递结果（data.duplicated=true 表示重复消息被忽略）
     */
    @PostMapping("/internal/notify")
    Result<Map<String, Object>> send(@RequestBody NotifyCommand command);

    /**
     * @brief 内部通知命令（与 notify 服务的 DTO 字段一致）
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    class NotifyCommand {
        /** @brief 幂等键：outbox eventId + 接收人 */
        private String eventId;
        private Long userId;
        private String type;
        private String title;
        private String content;
        private Long bizId;
    }
}
