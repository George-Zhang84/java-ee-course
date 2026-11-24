package com.zhj.newshub.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 新闻源：抓取参数化的核心。
 * 所有 CSS 选择器、分页规则、编码、限速都在这里，新增站点只需插入一行。
 */
@Data
@TableName("news_source")
public class NewsSource {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String name;
    private String code;
    private Long categoryId;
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
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    @TableLogic
    private Integer deleted;
}
