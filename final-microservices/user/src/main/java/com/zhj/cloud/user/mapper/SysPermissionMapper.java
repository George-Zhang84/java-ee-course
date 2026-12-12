package com.zhj.cloud.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zhj.cloud.user.entity.SysPermission;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * @brief 权限 Mapper
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
public interface SysPermissionMapper extends BaseMapper<SysPermission> {

    /**
     * @brief 查询某用户拥有的权限码（多角色取并集）
     * @param userId 用户 id
     * @return 权限码列表
     */
    @Select("SELECT DISTINCT p.code FROM sys_permission p "
            + "JOIN sys_role_permission rp ON rp.permission_id = p.id "
            + "JOIN sys_user_role ur ON ur.role_id = rp.role_id "
            + "WHERE ur.user_id = #{userId}")
    List<String> selectCodesByUserId(Long userId);
}
