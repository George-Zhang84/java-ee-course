package com.zhj.newshub.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zhj.newshub.entity.CrawlItem;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.Collection;
import java.util.List;

public interface CrawlItemMapper extends BaseMapper<CrawlItem> {

    @Select("""
            <script>
            SELECT * FROM crawl_item
            WHERE task_id = #{taskId}
              AND status IN
              <foreach collection="statuses" item="s" open="(" separator="," close=")">#{s}</foreach>
            ORDER BY page_no, id
            </script>
            """)
    List<CrawlItem> selectByStatuses(@Param("taskId") Long taskId, @Param("statuses") Collection<String> statuses);

    @Select("""
            SELECT COUNT(*) FROM crawl_item
            WHERE task_id = #{taskId} AND status = #{status}
            """)
    long countByStatus(@Param("taskId") Long taskId, @Param("status") String status);
}
