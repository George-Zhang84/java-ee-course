package com.zhj.newshub.dto.response;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 新闻详情：在列表字段基础上附带已清洗的正文 HTML。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class NewsDetailVO extends NewsListVO {

    private String contentHtml;
    private String contentText;
    private String author;
    private String url;
    private Integer status;
    private LocalDateTime crawlTime;
}
