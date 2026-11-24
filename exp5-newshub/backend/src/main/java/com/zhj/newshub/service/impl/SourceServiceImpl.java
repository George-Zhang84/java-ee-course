package com.zhj.newshub.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.zhj.newshub.common.BizException;
import com.zhj.newshub.common.ResultCode;
import com.zhj.newshub.config.NewsHubProperties;
import com.zhj.newshub.crawler.CrawlTaskManager;
import com.zhj.newshub.crawler.fetch.FetchResult;
import com.zhj.newshub.crawler.fetch.HostRateLimiter;
import com.zhj.newshub.crawler.fetch.HttpPageFetcher;
import com.zhj.newshub.crawler.parse.ArticleResult;
import com.zhj.newshub.crawler.parse.ListItem;
import com.zhj.newshub.crawler.parse.ListPageResult;
import com.zhj.newshub.crawler.parse.SourceParser;
import com.zhj.newshub.dto.request.SourceSaveRequest;
import com.zhj.newshub.dto.response.SourceTestVO;
import com.zhj.newshub.dto.response.SourceVO;
import com.zhj.newshub.entity.NewsCategory;
import com.zhj.newshub.entity.NewsSource;
import com.zhj.newshub.mapper.NewsCategoryMapper;
import com.zhj.newshub.mapper.NewsSourceMapper;
import com.zhj.newshub.service.SourceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 新闻源管理：参数化配置的 CRUD + “测试解析”。
 *
 * <p>测试解析会真实抓取列表第一页和第一条详情，把选择器命中数量、
 * 标题/日期/正文长度返回给管理员，确认无误后再保存。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SourceServiceImpl implements SourceService {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private final NewsSourceMapper sourceMapper;
    private final NewsCategoryMapper categoryMapper;
    private final CrawlTaskManager taskManager;
    private final HttpPageFetcher fetcher;
    private final HostRateLimiter rateLimiter;
    private final SourceParser parser;
    private final NewsHubProperties properties;

    @Override
    public List<SourceVO> list(boolean onlyEnabled) {
        List<NewsSource> sources = sourceMapper.selectList(new LambdaQueryWrapper<NewsSource>()
                .eq(onlyEnabled, NewsSource::getEnabled, 1)
                .orderByAsc(NewsSource::getSortOrder)
                .orderByAsc(NewsSource::getId));
        Map<Long, NewsCategory> categories = categoryMapper.selectList(null).stream()
                .collect(Collectors.toMap(NewsCategory::getId, Function.identity()));
        return sources.stream().map(source -> toVO(source, categories.get(source.getCategoryId()))).toList();
    }

    @Override
    public SourceVO get(Long id) {
        NewsSource source = requireSource(id);
        return toVO(source, categoryMapper.selectById(source.getCategoryId()));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SourceVO create(SourceSaveRequest request) {
        checkCodeUnique(request.getCode(), null);
        requireCategory(request.getCategoryId());
        NewsSource source = new NewsSource();
        apply(source, request);
        source.setConfigVersion(1);
        source.setCreatedAt(LocalDateTime.now());
        source.setUpdatedAt(LocalDateTime.now());
        source.setDeleted(0);
        sourceMapper.insert(source);
        return toVO(source, categoryMapper.selectById(source.getCategoryId()));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SourceVO update(Long id, SourceSaveRequest request) {
        NewsSource source = requireSource(id);
        checkCodeUnique(request.getCode(), id);
        requireCategory(request.getCategoryId());
        apply(source, request);
        source.setConfigVersion(source.getConfigVersion() == null ? 2 : source.getConfigVersion() + 1);
        source.setUpdatedAt(LocalDateTime.now());
        sourceMapper.updateById(source);
        return toVO(source, categoryMapper.selectById(source.getCategoryId()));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        requireSource(id);
        if (taskManager.isSourceRunning(id)) {
            throw new BizException(ResultCode.TASK_RUNNING, "该新闻源有任务在运行，无法删除");
        }
        sourceMapper.deleteById(id);
    }

    @Override
    public SourceTestVO test(Long id) {
        return doTest(requireSource(id));
    }

    @Override
    public SourceTestVO testConfig(SourceSaveRequest request) {
        NewsSource source = new NewsSource();
        apply(source, request);
        return doTest(source);
    }

    private SourceTestVO doTest(NewsSource source) {
        SourceTestVO result = new SourceTestVO();
        long start = System.currentTimeMillis();
        double qps = source.getQps() == null ? properties.getCrawl().getPageQps()
                : Math.min(properties.getCrawl().getPageQps(), source.getQps().doubleValue());
        try {
            rateLimiter.acquirePage(source.getListUrl(), qps);
            FetchResult listFetch = fetcher.fetchPageWithRetry(source.getListUrl(), source.getCharset());
            result.setHttpStatus(listFetch.statusCode());
            ListPageResult list = parser.parseList(source, listFetch.body(), listFetch.finalUrl(), 1);
            result.setPageTitle(list.getPageTitle());
            result.setTotalText(list.getTotalText());
            result.setItemCount(list.getItems().size());
            result.getWarnings().addAll(list.getWarnings());

            int sampleSize = Math.min(5, list.getItems().size());
            for (int i = 0; i < sampleSize; i++) {
                ListItem item = list.getItems().get(i);
                SourceTestVO.Sample sample = new SourceTestVO.Sample();
                sample.setTitle(item.getTitle());
                sample.setUrl(item.getUrl());
                sample.setPublishTime(item.getPublishTime() == null ? null : item.getPublishTime().format(DATE));
                result.getSamples().add(sample);
            }

            if (!list.getItems().isEmpty()) {
                ListItem first = list.getItems().get(0);
                rateLimiter.acquirePage(first.getUrl(), qps);
                FetchResult detailFetch = fetcher.fetchPageWithRetry(first.getUrl(), source.getCharset());
                ArticleResult article = parser.parseArticle(source, detailFetch.body(), detailFetch.finalUrl());
                result.setDetailTitle(article.getTitle());
                result.setDetailPublishTime(article.getPublishTime() == null ? null
                        : article.getPublishTime().format(DATE));
                result.setContentLength(article.getContentText().length());
                String preview = article.getContentText();
                result.setContentPreview(preview.length() > 200 ? preview.substring(0, 200) + "…" : preview);
                result.getWarnings().addAll(article.getWarnings());
            }
            result.setOk(result.getItemCount() > 0);
            if (result.getItemCount() == 0) {
                result.setError("列表选择器没有匹配到新闻，请检查 listItemSelector");
            }
        } catch (Exception e) {
            result.setOk(false);
            result.setError(e.getMessage());
            log.warn("测试解析失败 source={} msg={}", source.getListUrl(), e.getMessage());
        } finally {
            result.setElapsedMs(System.currentTimeMillis() - start);
        }
        return result;
    }

    private void apply(NewsSource source, SourceSaveRequest request) {
        source.setName(request.getName().trim());
        source.setCode(request.getCode().trim());
        source.setCategoryId(request.getCategoryId());
        source.setHomeUrl(request.getHomeUrl().trim());
        source.setListUrl(request.getListUrl().trim());
        source.setCharset(defaultIfBlank(request.getCharset(), "UTF-8"));
        source.setListItemSelector(request.getListItemSelector());
        source.setTitleSelector(request.getTitleSelector());
        source.setLinkSelector(request.getLinkSelector());
        source.setDateSelector(request.getDateSelector());
        source.setSummarySelector(request.getSummarySelector());
        source.setArticleUrlRegex(request.getArticleUrlRegex());
        source.setNextPageSelector(request.getNextPageSelector());
        source.setPageUrlTemplate(request.getPageUrlTemplate());
        source.setDatePattern(defaultIfBlank(request.getDatePattern(), "yyyy.MM.dd"));
        source.setContentSelector(request.getContentSelector());
        source.setContentTitleSelector(request.getContentTitleSelector());
        source.setContentDateSelector(request.getContentDateSelector());
        source.setContentSourceRegex(request.getContentSourceRegex());
        source.setQps(request.getQps() == null ? BigDecimal.ONE : request.getQps());
        source.setMaxPages(request.getMaxPages() == null ? 3 : request.getMaxPages());
        source.setEnabled(request.getEnabled() == null ? 1 : request.getEnabled());
        source.setSortOrder(request.getSortOrder() == null ? 0 : request.getSortOrder());
        source.setRemark(request.getRemark());
    }

    private SourceVO toVO(NewsSource source, NewsCategory category) {
        SourceVO vo = new SourceVO();
        vo.setId(source.getId());
        vo.setName(source.getName());
        vo.setCode(source.getCode());
        vo.setCategoryId(source.getCategoryId());
        if (category != null) {
            vo.setCategoryName(category.getName());
            vo.setCategoryColor(category.getColor());
        }
        vo.setHomeUrl(source.getHomeUrl());
        vo.setListUrl(source.getListUrl());
        vo.setCharset(source.getCharset());
        vo.setListItemSelector(source.getListItemSelector());
        vo.setTitleSelector(source.getTitleSelector());
        vo.setLinkSelector(source.getLinkSelector());
        vo.setDateSelector(source.getDateSelector());
        vo.setSummarySelector(source.getSummarySelector());
        vo.setArticleUrlRegex(source.getArticleUrlRegex());
        vo.setNextPageSelector(source.getNextPageSelector());
        vo.setPageUrlTemplate(source.getPageUrlTemplate());
        vo.setDatePattern(source.getDatePattern());
        vo.setContentSelector(source.getContentSelector());
        vo.setContentTitleSelector(source.getContentTitleSelector());
        vo.setContentDateSelector(source.getContentDateSelector());
        vo.setContentSourceRegex(source.getContentSourceRegex());
        vo.setQps(source.getQps());
        vo.setMaxPages(source.getMaxPages());
        vo.setEnabled(source.getEnabled());
        vo.setSortOrder(source.getSortOrder());
        vo.setRemark(source.getRemark());
        vo.setConfigVersion(source.getConfigVersion());
        vo.setUpdatedAt(source.getUpdatedAt());
        return vo;
    }

    private NewsSource requireSource(Long id) {
        NewsSource source = sourceMapper.selectById(id);
        if (source == null) {
            throw new BizException(ResultCode.NOT_FOUND, "新闻源不存在");
        }
        return source;
    }

    private void requireCategory(Long categoryId) {
        if (categoryMapper.selectById(categoryId) == null) {
            throw new BizException(ResultCode.PARAM_ERROR, "分类不存在");
        }
    }

    private void checkCodeUnique(String code, Long excludeId) {
        Long count = sourceMapper.selectCount(new LambdaQueryWrapper<NewsSource>()
                .eq(NewsSource::getCode, code)
                .ne(excludeId != null, NewsSource::getId, excludeId));
        if (count != null && count > 0) {
            throw new BizException(ResultCode.REPEAT_SUBMIT, "新闻源编码已存在");
        }
    }

    private String defaultIfBlank(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }
}
