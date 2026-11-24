package com.zhj.newshub.crawler.parse;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class ListItem {

    private String title;
    private String url;
    private LocalDateTime publishTime;
    private String summary;
}
