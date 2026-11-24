package com.zhj.newshub.dto.response;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 新闻列表项（不含正文，避免列表接口传输大字段）。
 */
@Data
public class NewsListVO {

    private Long id;
    private String title;
    private String summary;
    private String coverImage;
    private String origin;
    private LocalDateTime publishTime;
    private Integer viewCount;
    private Integer favoriteCount;
    private Long categoryId;
    private String categoryCode;
    private String categoryName;
    private String categoryColor;
    private String sourceName;
    private Integer wordCount;
    /** 当前登录用户是否已收藏；未登录为 false */
    private Boolean favorited;
}
