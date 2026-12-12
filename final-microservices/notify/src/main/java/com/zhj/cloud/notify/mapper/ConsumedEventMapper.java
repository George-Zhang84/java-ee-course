package com.zhj.cloud.notify.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zhj.cloud.notify.entity.ConsumedEvent;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;

/**
 * @brief 已消费事件 Mapper
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
public interface ConsumedEventMapper extends BaseMapper<ConsumedEvent> {

    /**
     * @brief 尝试登记事件（幂等闸门）
     *
     * <p>用 {@code INSERT IGNORE} 而不是"先查后插"：后者在并发下会两个请求都查到不存在，
     * 然后一个成功一个报唯一键冲突，还得再写 catch；INSERT IGNORE 一步搞定，
     * 返回 0 行就说明这条事件已经被消费过。
     *
     * @param eventId 事件 id（上游 outbox eventId + 接收人）
     * @param eventType 事件类型
     * @return 1 表示首次登记，0 表示重复
     */
    @Insert("INSERT IGNORE INTO consumed_event (event_id, event_type, create_time) "
            + "VALUES (#{eventId}, #{eventType}, NOW())")
    int tryConsume(@Param("eventId") String eventId, @Param("eventType") String eventType);
}
