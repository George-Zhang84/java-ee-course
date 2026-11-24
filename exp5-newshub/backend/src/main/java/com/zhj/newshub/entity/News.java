package com.zhj.newshub.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("news")
public class News {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long sourceId;
    private Long categoryId;
    private String title;
    private String url;
    /** URL 规范化后的 MD5，唯一索引，去重的最终防线 */
    private String urlMd5;
    private String summary;
    private String contentHtml;
    private String contentText;
    private String coverImage;
    private String author;
    private String origin;
    private LocalDateTime publishTime;
    private LocalDateTime crawlTime;
    private Integer wordCount;
    private Integer viewCount;
    private Integer favoriteCount;
    /** 1 上线 0 下线 */
    private Integer status;
    private String contentHash;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
