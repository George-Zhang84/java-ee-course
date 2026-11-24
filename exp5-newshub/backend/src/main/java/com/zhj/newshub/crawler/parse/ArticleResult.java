package com.zhj.newshub.crawler.parse;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
public class ArticleResult {

    private String title;
    private LocalDateTime publishTime;
    private String contentHtml;
    private String contentText;
    private String summary;
    private String coverUrl;
    private String author;
    private String origin;
    private List<String> images = new ArrayList<>();
    private int wordCount;
    private String contentHash;
    private String finalUrl;
    private List<String> warnings = new ArrayList<>();
}
