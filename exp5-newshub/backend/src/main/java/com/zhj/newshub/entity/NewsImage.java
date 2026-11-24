package com.zhj.newshub.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("news_image")
public class NewsImage {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long newsId;
    private String originUrl;
    private String urlMd5;
    private String localPath;
    private Long fileSize;
    private String contentType;
    private Integer status;
    private LocalDateTime createdAt;
}
