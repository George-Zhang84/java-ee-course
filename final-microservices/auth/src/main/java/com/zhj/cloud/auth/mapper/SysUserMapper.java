package com.zhj.cloud.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zhj.cloud.auth.entity.SysUser;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * @brief 用户 Mapper
 *
 * 除基础 CRUD 外，提供两个 RBAC 聚合查询：一次拿到用户的角色码与权限码。
 * 用 JOIN 而不是逐表查询，登录时只多两次 SQL，避免 N+1。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
public interface SysUserMapper extends BaseMapper<SysUser> {

    /**
     * @brief 查询用户拥有的角色码
     * @param userId 用户 id
     * @return 角色码列表
     */
    @Select("SELECT r.code FROM sys_role r "
            + "JOIN sys_user_role ur ON ur.role_id = r.id "
            + "WHERE ur.user_id = #{userId}")
    List<String> selectRoleCodes(@Param("userId") Long userId);

    /**
     * @brief 查询用户拥有的权限码（多角色取并集）
     * @param userId 用户 id
     * @return 权限码列表
     */
    @Select("SELECT DISTINCT p.code FROM sys_permission p "
            + "JOIN sys_role_permission rp ON rp.permission_id = p.id "
            + "JOIN sys_user_role ur ON ur.role_id = rp.role_id "
            + "WHERE ur.user_id = #{userId}")
    List<String> selectPermissionCodes(@Param("userId") Long userId);
}
