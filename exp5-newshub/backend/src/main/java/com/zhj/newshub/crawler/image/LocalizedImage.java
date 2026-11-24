package com.zhj.newshub.crawler.image;

import lombok.Data;

/**
 * 单张图片的本地化结果。
 */
@Data
public class LocalizedImage {

    private String originUrl;
    private String localPath;
    private long size;
    private String contentType;
    private boolean success;
    private String error;
}
