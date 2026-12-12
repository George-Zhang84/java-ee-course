package com.zhj.cloud.wallet.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * @brief 幂等记录（wallet_db.idempotency_record）
 *
 * 唯一索引 {@code uk_idem_key} 是幂等的唯一裁决者：插入成功说明"第一次处理"，
 * 插入冲突说明"已经处理过"，直接返回成功、不再扣钱。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Data
@TableName("idempotency_record")
public class IdempotencyRecord {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String idemKey;

    private String bizType;

    private LocalDateTime createTime;
}
