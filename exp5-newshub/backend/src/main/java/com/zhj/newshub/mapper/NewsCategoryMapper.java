package com.zhj.newshub.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zhj.newshub.entity.NewsCategory;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Param;

public interface NewsCategoryMapper extends BaseMapper<NewsCategory> {

    /**
     * 单条 SQL 完成“无引用才删除”，避免先查后删的并发窗口。
     */
    @Delete("""
            DELETE FROM news_category
            WHERE id = #{id}
              AND NOT EXISTS (SELECT 1 FROM news n WHERE n.category_id = #{id})
              AND NOT EXISTS (SELECT 1 FROM news_source s WHERE s.category_id = #{id} AND s.deleted = 0)
            """)
    int deleteIfUnreferenced(@Param("id") Long id);
}
