package com.zhj.cloud.notify.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zhj.cloud.notify.entity.Notification;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

/**
 * @brief 通知 Mapper
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
public interface NotificationMapper extends BaseMapper<Notification> {

    /**
     * @brief 标记单条已读（限定本人，防越权）
     * @param id 通知 id
     * @param userId 当前用户
     * @return 影响行数
     */
    @Update("UPDATE notification SET read_flag = 1 WHERE id = #{id} AND user_id = #{userId} AND read_flag = 0")
    int markRead(@Param("id") Long id, @Param("userId") Long userId);

    /**
     * @brief 全部标记已读
     * @param userId 当前用户
     * @return 影响行数
     */
    @Update("UPDATE notification SET read_flag = 1 WHERE user_id = #{userId} AND read_flag = 0")
    int markAllRead(@Param("userId") Long userId);
}
