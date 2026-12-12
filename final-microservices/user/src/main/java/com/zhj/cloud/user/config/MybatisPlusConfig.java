package com.zhj.cloud.user.config;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * @brief MyBatis-Plus 配置
 *
 * 注册分页插件。注意从 3.5.9 起 jsqlparser 被拆成独立模块，
 * 缺少 {@code mybatis-plus-jsqlparser} 依赖会在启动时报
 * {@code ClassNotFoundException: PaginationInnerInterceptor}。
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
