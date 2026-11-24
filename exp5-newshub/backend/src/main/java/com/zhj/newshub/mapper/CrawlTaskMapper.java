package com.zhj.newshub.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zhj.newshub.entity.CrawlTask;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;

public interface CrawlTaskMapper extends BaseMapper<CrawlTask> {

    /**
     * 应用重启后，把上次异常退出遗留的 RUNNING 任务标记为 STOPPED，
     * 这样用户可以一键断点续爬。
     *
     * <p>时间由 Java 传入：容器 MySQL 默认 UTC，而应用内时间是
     * Asia/Shanghai，不能让数据库 NOW() 再参与业务时间计算。
     */
    @Update("""
            UPDATE crawl_task
            SET status = 'STOPPED', end_time = #{now},
                duration_ms = TIMESTAMPDIFF(MICROSECOND, start_time, #{now}) / 1000,
                error_msg = #{reason}
            WHERE status = 'RUNNING'
            """)
    int markRunningAsStopped(@Param("reason") String reason, @Param("now") LocalDateTime now);

    /**
     * 排队中但进程已经重启的任务也不会再执行，同样标记 STOPPED。
     */
    @Update("""
            UPDATE crawl_task
            SET status = 'STOPPED', end_time = #{now},
                error_msg = #{reason}
            WHERE status = 'PENDING'
            """)
    int markPendingAsStopped(@Param("reason") String reason, @Param("now") LocalDateTime now);

    @Select("""
            SELECT * FROM crawl_task
            WHERE status = 'SUCCESS'
            ORDER BY end_time DESC
            LIMIT 1
            """)
    CrawlTask selectLatestSuccess();
}
