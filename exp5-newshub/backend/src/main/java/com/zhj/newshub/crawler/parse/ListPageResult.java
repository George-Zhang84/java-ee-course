package com.zhj.newshub.crawler.parse;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class ListPageResult {

    private String pageTitle;
    private String totalText;
    private List<ListItem> items = new ArrayList<>();
    private String nextPageUrl;
    private List<String> warnings = new ArrayList<>();
}
