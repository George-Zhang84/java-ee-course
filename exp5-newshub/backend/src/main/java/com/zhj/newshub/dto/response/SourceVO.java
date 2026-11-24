package com.zhj.newshub.dto.response;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 新闻源配置视图：给后台配置页使用。
 */
@Data
public class SourceVO {

    private Long id;
    private String name;
    private String code;
    private Long categoryId;
    private String categoryName;
    private String categoryColor;
    private String homeUrl;
    private String listUrl;
    private String charset;
    private String listItemSelector;
    private String titleSelector;
    private String linkSelector;
    private String dateSelector;
    private String summarySelector;
    private String articleUrlRegex;
    private String nextPageSelector;
    private String pageUrlTemplate;
    private String datePattern;
    private String contentSelector;
    private String contentTitleSelector;
    private String contentDateSelector;
    private String contentSourceRegex;
    private BigDecimal qps;
    private Integer maxPages;
    private Integer enabled;
    private Integer sortOrder;
    private String remark;
    private Integer configVersion;
    private LocalDateTime updatedAt;
}
