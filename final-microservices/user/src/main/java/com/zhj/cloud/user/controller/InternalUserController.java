package com.zhj.cloud.user.controller;

import com.zhj.cloud.common.result.Result;
import com.zhj.cloud.user.entity.SysUser;
import com.zhj.cloud.user.mapper.SysUserMapper;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * @brief 内部用户查询接口（供 product / order 等服务补齐昵称、头像、信用分）
 *
 * 只通过内部签名调用：网关不会转发 {@code /internal/**}，
 * 无签名的直连请求会被 {@code IdentityContextFilter} 拒绝。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Slf4j
@RestController
@RequestMapping("/internal/users")
@RequiredArgsConstructor
public class InternalUserController {

    /** @brief 单次批量的最大 id 数，防止恶意构造超长 URL */
    private static final int MAX_BATCH = 100;

    private final SysUserMapper userMapper;

    /**
     * @brief 批量查询用户简要信息
     * @param ids 逗号分隔的用户 id
     * @return 用户简要信息列表（不存在或已删除的自动忽略）
     */
    @GetMapping("/batch")
    public Result<List<Map<String, Object>>> batch(@RequestParam("ids") String ids) {
        List<Long> userIds = new ArrayList<>();
        Arrays.stream(ids.split(","))
                .map(String::trim)
                .filter(item -> !item.isEmpty())
                .limit(MAX_BATCH)
                .forEach(item -> {
                    try {
                        userIds.add(Long.valueOf(item));
                    } catch (NumberFormatException ignored) {
                        // 忽略非法 id
                    }
                });

        List<Map<String, Object>> result = new ArrayList<>();
        if (!userIds.isEmpty()) {
            for (SysUser user : userMapper.selectBatchIds(userIds)) {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("id", user.getId());
                item.put("nickname", user.getNickname());
                item.put("avatar", user.getAvatar());
                item.put("creditScore", user.getCreditScore());
                result.add(item);
            }
        }
        return Result.ok(result);
    }

    /**
     * @brief 调整用户信用分（评价域调用）
     *
     * <p>为什么单独开一个内部接口而不是让 order 直接写 user_db：
     * 数据归属 user 服务，跨服务只能通过接口改数据，否则"用户表归谁"就没有答案，
     * 后面也做不到独立演进。增量在 SQL 里原子累加并夹取上下限。
     *
     * @param id 用户 id
     * @param command 增量命令
     * @return 空响应
     */
    @PostMapping("/{id}/credit")
    public Result<Void> adjustCredit(@PathVariable("id") Long id, @RequestBody CreditCommand command) {
        if (command == null || command.getDelta() == null || command.getDelta() == 0) {
            return Result.ok();
        }
        int rows = userMapper.adjustCreditScore(id, command.getDelta());
        if (rows == 0) {
            log.warn("信用分调整未生效 userId={} delta={}", id, command.getDelta());
        } else {
            log.info("信用分调整 userId={} delta={}", id, command.getDelta());
        }
        return Result.ok();
    }

    /**
     * @brief 信用分调整命令
     */
    @Data
    public static class CreditCommand {

        @NotNull(message = "增量不能为空")
        private Integer delta;
    }
}
