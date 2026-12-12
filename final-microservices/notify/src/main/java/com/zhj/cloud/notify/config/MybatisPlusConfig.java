package com.zhj.cloud.notify.config;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * @brief MyBatis-Plus 配置（分页插件）
 *
 * <p>不注册这个拦截器时 {@code selectPage} 不会拼接 LIMIT、也不会执行 count，
 * 表现为"列表有数据但 total 恒为 0"，前端分页器直接失效。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Configuration
public class MybatisPlusConfig {

    /**
     * @brief 分页拦截器
     * @return 插件对象
     */
    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
        interceptor.addInnerInterceptor(new PaginationInnerInterceptor(DbType.MYSQL));
        return interceptor;
    }
}
