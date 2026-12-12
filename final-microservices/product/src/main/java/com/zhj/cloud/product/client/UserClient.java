package com.zhj.cloud.product.client;

import com.zhj.cloud.common.result.Result;
import com.zhj.cloud.product.dto.UserBrief;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

/**
 * @brief 用户服务 Feign 客户端
 *
 * 商品列表要展示卖家昵称，但昵称属于 user_db。这里一次批量查回多个用户，
 * 避免逐条调用（N+1）；调用失败时降级为昵称为空，不影响商品本身展示。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@FeignClient(name = "trade-user")
public interface UserClient {

    /**
     * @brief 批量查询用户简要信息
     * @param ids 逗号分隔的用户 id
     * @return 用户简要信息列表
     */
    @GetMapping("/internal/users/batch")
    Result<List<UserBrief>> batch(@RequestParam("ids") String ids);
}
