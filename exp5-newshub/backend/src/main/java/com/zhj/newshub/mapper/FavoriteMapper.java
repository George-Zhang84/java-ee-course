package com.zhj.newshub.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zhj.newshub.entity.Favorite;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.Collection;
import java.util.List;

public interface FavoriteMapper extends BaseMapper<Favorite> {

    @Select("""
            <script>
            SELECT news_id FROM favorite
            WHERE user_id = #{userId}
              AND news_id IN
              <foreach collection="newsIds" item="id" open="(" separator="," close=")">#{id}</foreach>
            </script>
            """)
    List<Long> selectFavoritedNewsIds(@Param("userId") Long userId, @Param("newsIds") Collection<Long> newsIds);
}
