package com.zhj.cloud.wallet;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;

/**
 * @brief 钱包服务启动类
 *
 * <p>职责：账户余额、充值、流水，以及供 order 编排使用的幂等扣款/入账接口。
 * 余额从 user_db 独立到 wallet_db 后，这里是全系统唯一的"钱"的写入口。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@SpringBootApplication
@EnableDiscoveryClient
@EnableFeignClients(basePackages = "com.zhj.cloud.wallet.client")
@MapperScan("com.zhj.cloud.wallet.mapper")
public class WalletApplication {

    public static void main(String[] args) {
        SpringApplication.run(WalletApplication.class, args);
    }
}
