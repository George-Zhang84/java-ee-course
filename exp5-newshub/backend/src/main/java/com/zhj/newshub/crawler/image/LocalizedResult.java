package com.zhj.newshub.crawler.image;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class LocalizedResult {

    private String contentHtml;
    private String coverImage;
    private List<LocalizedImage> images = new ArrayList<>();
    private int localizedCount;
}
