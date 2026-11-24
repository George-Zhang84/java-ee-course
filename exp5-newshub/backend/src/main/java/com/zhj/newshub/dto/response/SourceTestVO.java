package com.zhj.newshub.dto.response;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * “测试解析”结果：管理员改完选择器后先试跑一页，确认无误再保存。
 */
@Data
public class SourceTestVO {

    private boolean ok;
    private int httpStatus;
    private long elapsedMs;
    private String pageTitle;
    private String totalText;
    private int itemCount;
    private List<Sample> samples = new ArrayList<>();
    private String detailTitle;
    private String detailPublishTime;
    private int contentLength;
    private String contentPreview;
    private List<String> warnings = new ArrayList<>();
    private String error;

    @Data
    public static class Sample {
        private String title;
        private String url;
        private String publishTime;
    }
}
