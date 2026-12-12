package com.zhj.cloud.order.client;

import com.zhj.cloud.common.result.Result;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

/**
 * @brief 用户服务 Feign 客户端（订单快照需要买卖双方昵称，评价需要调整信用分）
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@FeignClient(name = "trade-user")
public interface UserClient {

    /**
     * @brief 批量查询用户简要信息
     * @param ids 逗号分隔的用户 id
     * @return 用户列表
     */
    @GetMapping("/internal/users/batch")
    Result<List<UserBrief>> batch(@RequestParam("ids") String ids);

    /**
     * @brief 调整用户信用分（好评 +1 / 差评 -2，服务端限制 0~150）
     * @param userId 用户 id
     * @param delta 增量
     * @return 空响应
     */
    @PostMapping("/internal/users/{id}/credit")
    Result<Void> adjustCredit(@PathVariable("id") Long userId, @RequestBody CreditCommand delta);

    /**
     * @brief 用户简要信息
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    class UserBrief {
        private Long id;
        private String nickname;
        private String avatar;
        private Integer creditScore;
    }

    /**
     * @brief 信用分调整命令
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    class CreditCommand {
        private Integer delta;
    }
}
