package com.zhj.newshub.dto.request;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 新闻源新增/修改请求。
 *
 * <p>所有选择器都可由管理员在页面上调整，保存前可用“测试解析”验证，
 * 因此换一个学院站点不需要重新打包发布。
 */
@Data
public class SourceSaveRequest {

    @NotBlank(message = "名称不能为空")
    @Size(max = 100, message = "名称过长")
    private String name;

    @NotBlank(message = "编码不能为空")
    @Pattern(regexp = "^[a-z0-9][a-z0-9-]{1,49}$", message = "编码为 2-50 位小写字母、数字或中划线")
    private String code;

    @NotNull(message = "请选择分类")
    private Long categoryId;

    @NotBlank(message = "站点首页不能为空")
    @Pattern(regexp = "^https?://.+", message = "首页必须是 http(s) 地址")
    private String homeUrl;

    @NotBlank(message = "列表页不能为空")
    @Pattern(regexp = "^https?://.+", message = "列表页必须是 http(s) 地址")
    private String listUrl;

    @Size(max = 20)
    private String charset = "UTF-8";

    @NotBlank(message = "列表项选择器不能为空")
    @Size(max = 200)
    private String listItemSelector = "ul.jl-list1 > li";

    @NotBlank(message = "标题选择器不能为空")
    @Size(max = 200)
    private String titleSelector = ".tit";

    @NotBlank(message = "链接选择器不能为空")
    @Size(max = 200)
    private String linkSelector = "a.con";

    @Size(max = 200)
    private String dateSelector = ".date span:first-child";

    @Size(max = 200)
    private String summarySelector;

    @Size(max = 300, message = "详情链接正则过长")
    private String articleUrlRegex;

    @Size(max = 200)
    private String nextPageSelector = ".pagebar .p_next a";

    @Size(max = 500)
    private String pageUrlTemplate;

    @Size(max = 50)
    private String datePattern = "yyyy.MM.dd";

    @NotBlank(message = "正文选择器不能为空")
    @Size(max = 200)
    private String contentSelector = "#vsb_content";

    @Size(max = 200)
    private String contentTitleSelector = "h1.tit";

    @Size(max = 200)
    private String contentDateSelector = ".info span:first-child";

    @Size(max = 200)
    private String contentSourceRegex = "来源[：:]([^ ，。；]{1,60})";

    @DecimalMin(value = "0.1", message = "QPS 不能低于 0.1")
    @DecimalMax(value = "5.0", message = "QPS 不能高于 5（礼貌抓取）")
    private BigDecimal qps = BigDecimal.ONE;

    @Min(value = 1, message = "至少抓 1 页")
    @Max(value = 50, message = "最多抓 50 页")
    private Integer maxPages = 3;

    private Integer enabled = 1;

    private Integer sortOrder = 0;

    @Size(max = 500, message = "备注过长")
    private String remark;
}
