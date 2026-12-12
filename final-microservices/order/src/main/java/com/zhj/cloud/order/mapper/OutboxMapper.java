package com.zhj.cloud.order.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zhj.cloud.order.entity.OutboxMessage;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;

/**
 * @brief 本地消息表 Mapper
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
public interface OutboxMapper extends BaseMapper<OutboxMessage> {

    /**
     * @brief 查询待投递消息
     * @param now 当前时间
     * @param limit 批量上限
     * @return 待投递消息
     */
    @Select("SELECT * FROM outbox_message WHERE status = 'PENDING' AND next_retry_time <= #{now} "
            + "ORDER BY id LIMIT #{limit}")
    List<OutboxMessage> findPending(@Param("now") LocalDateTime now, @Param("limit") int limit);

    /**
     * @brief 抢占一条待投递消息（租约）
     *
     * 多实例同时扫描时，只有条件更新成功（返回 1）的实例负责投递；
     * 把 next_retry_time 推后一个租约时长，若该实例投递途中崩溃，租约到期后其它实例可重新抢占。
     *
     * @param id 消息 id
     * @param now 当前时间（与扫描时一致）
     * @param leaseUntil 租约到期时间
     * @return 1 表示抢占成功，0 表示已被其它实例抢走或状态已变
     */
    @Update("UPDATE outbox_message SET next_retry_time = #{leaseUntil}, update_time = NOW() "
            + "WHERE id = #{id} AND status = 'PENDING' AND next_retry_time <= #{now}")
    int claim(@Param("id") Long id, @Param("now") LocalDateTime now,
              @Param("leaseUntil") LocalDateTime leaseUntil);

    /**
     * @brief 标记投递成功
     * @param id 消息 id
     * @return 影响行数
     */
    @Update("UPDATE outbox_message SET status = 'SENT', update_time = NOW() WHERE id = #{id}")
    int markSent(@Param("id") Long id);

    /**
     * @brief 记录一次失败并按退避时间重试
     * @param id 消息 id
     * @param retryCount 已重试次数
     * @param nextRetryTime 下次重试时间
     * @param failed 是否已达上限（FAILED）
     * @return 影响行数
     */
    @Update("UPDATE outbox_message SET retry_count = #{retryCount}, next_retry_time = #{nextRetryTime}, "
            + "status = #{status}, update_time = NOW() WHERE id = #{id}")
    int markRetry(@Param("id") Long id, @Param("retryCount") int retryCount,
                  @Param("nextRetryTime") LocalDateTime nextRetryTime, @Param("status") String status);
}
