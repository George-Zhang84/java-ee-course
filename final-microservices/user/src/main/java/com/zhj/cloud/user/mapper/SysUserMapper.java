package com.zhj.cloud.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zhj.cloud.user.dto.UserRoleCode;
import com.zhj.cloud.user.entity.SysUser;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.Collection;
import java.util.List;

/**
 * @brief 用户 Mapper
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
public interface SysUserMapper extends BaseMapper<SysUser> {

    /**
     * @brief 批量查询用户角色码（一次 IN 查询替代逐行查）
     * @param userIds 用户 id 集合
     * @return 用户-角色码投影
     */
    @Select("<script>SELECT ur.user_id AS userId, r.code AS code FROM sys_user_role ur "
            + "JOIN sys_role r ON r.id = ur.role_id "
            + "WHERE ur.user_id IN "
            + "<foreach collection='userIds' item='id' open='(' separator=',' close=')'>#{id}</foreach>"
            + "</script>")
    List<UserRoleCode> selectRolesByUserIds(@Param("userIds") Collection<Long> userIds);

    /**
     * @brief 查询单个用户的角色码
     * @param userId 用户 id
     * @return 角色码列表
     */
    @Select("SELECT r.code FROM sys_role r JOIN sys_user_role ur ON ur.role_id = r.id WHERE ur.user_id = #{userId}")
    List<String> selectRoleCodes(@Param("userId") Long userId);

    /**
     * @brief 信用分调整（好评 +1 / 差评 -2）
     *
     * <p>区间在 SQL 里用 LEAST/GREATEST 夹到 0~150：100 是基准分，高于 100 表示历史好评多。
     * 把"上下限"写进 SQL 而不是 Java，是为了并发调整时也不会越界（原子读改写）。
     *
     * @param userId 用户 id
     * @param delta 增量
     * @return 影响行数
     */
    @Update("UPDATE sys_user SET credit_score = LEAST(150, GREATEST(0, credit_score + #{delta})) "
            + "WHERE id = #{userId} AND deleted = 0")
    int adjustCreditScore(@Param("userId") Long userId, @Param("delta") int delta);
}
