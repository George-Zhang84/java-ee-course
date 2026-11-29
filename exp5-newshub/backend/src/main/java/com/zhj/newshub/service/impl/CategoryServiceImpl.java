package com.zhj.newshub.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.zhj.newshub.common.BizException;
import com.zhj.newshub.common.ResultCode;
import com.zhj.newshub.dto.request.CategorySaveRequest;
import com.zhj.newshub.dto.response.CategoryVO;
import com.zhj.newshub.entity.News;
import com.zhj.newshub.entity.NewsCategory;
import com.zhj.newshub.entity.NewsSource;
import com.zhj.newshub.mapper.NewsCategoryMapper;
import com.zhj.newshub.mapper.NewsMapper;
import com.zhj.newshub.mapper.NewsSourceMapper;
import com.zhj.newshub.service.CategoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class CategoryServiceImpl implements CategoryService {

    private final NewsCategoryMapper categoryMapper;
    private final NewsMapper newsMapper;
    private final NewsSourceMapper sourceMapper;

    @Override
    public List<CategoryVO> listEnabled() {
        return list(false);
    }

    @Override
    public List<CategoryVO> listAll() {
        return list(true);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CategoryVO create(CategorySaveRequest request) {
        checkCodeUnique(request.getCode(), null);
        NewsCategory category = new NewsCategory();
        apply(category, request);
        category.setCreatedAt(LocalDateTime.now());
        category.setUpdatedAt(LocalDateTime.now());
        categoryMapper.insert(category);
        return toVO(category, 0L, 0L);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CategoryVO update(Long id, CategorySaveRequest request) {
        NewsCategory category = categoryMapper.selectById(id);
        if (category == null) {
            throw new BizException(ResultCode.NOT_FOUND, "分类不存在");
        }
        checkCodeUnique(request.getCode(), id);
        apply(category, request);
        category.setUpdatedAt(LocalDateTime.now());
        categoryMapper.updateById(category);
        return toVO(category, 0L, 0L);
    }

    private List<CategoryVO> list(boolean includeDisabled) {
        List<NewsCategory> categories = categoryMapper.selectList(new LambdaQueryWrapper<NewsCategory>()
                .eq(!includeDisabled, NewsCategory::getEnabled, 1)
                .orderByAsc(NewsCategory::getSortOrder)
                .orderByAsc(NewsCategory::getId));
        // 管理端口径：停用分类、已下线新闻也算引用；否则会出现“新闻数 0 却删不掉”
        return categories.stream()
                .map(category -> {
                    Long newsCount = newsMapper.selectCount(new LambdaQueryWrapper<News>()
                            .eq(News::getCategoryId, category.getId()));
                    Long sourceCount = sourceMapper.selectCount(new LambdaQueryWrapper<NewsSource>()
                            .eq(NewsSource::getCategoryId, category.getId()));
                    return toVO(category, newsCount == null ? 0L : newsCount,
                            sourceCount == null ? 0L : sourceCount);
                })
                .toList();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        NewsCategory category = categoryMapper.selectById(id);
        if (category == null) {
            throw new BizException(ResultCode.NOT_FOUND, "分类不存在");
        }
        long newsCount = newsMapper.selectCount(new LambdaQueryWrapper<News>()
                .eq(News::getCategoryId, id));
        long sourceCount = sourceMapper.selectCount(new LambdaQueryWrapper<NewsSource>()
                .eq(NewsSource::getCategoryId, id));
        if (newsCount > 0 || sourceCount > 0) {
            throw new BizException(ResultCode.STATE_CONFLICT,
                    "分类已被 " + sourceCount + " 个新闻源、" + newsCount + " 条新闻引用，不能删除；请先迁移或停用");
        }
        // 条件删除把“检查引用”和“删除”合并为一条 SQL，避免检查后被并发插入
        int deleted = categoryMapper.deleteIfUnreferenced(id);
        if (deleted == 0) {
            throw new BizException(ResultCode.STATE_CONFLICT, "分类仍被引用，不能删除；请刷新后重试");
        }
    }

    private void apply(NewsCategory category, CategorySaveRequest request) {
        category.setCode(request.getCode().trim());
        category.setName(request.getName().trim());
        category.setColor(request.getColor() == null ? "#A6192E" : request.getColor());
        category.setDescription(request.getDescription());
        category.setSortOrder(request.getSortOrder() == null ? 0 : request.getSortOrder());
        category.setEnabled(request.getEnabled() == null ? 1 : request.getEnabled());
    }

    private void checkCodeUnique(String code, Long excludeId) {
        Long count = categoryMapper.selectCount(new LambdaQueryWrapper<NewsCategory>()
                .eq(NewsCategory::getCode, code)
                .ne(excludeId != null, NewsCategory::getId, excludeId));
        if (count != null && count > 0) {
            throw new BizException(ResultCode.REPEAT_SUBMIT, "分类编码已存在");
        }
    }

    private CategoryVO toVO(NewsCategory category, Long newsCount, Long sourceCount) {
        CategoryVO vo = new CategoryVO();
        vo.setId(category.getId());
        vo.setCode(category.getCode());
        vo.setName(category.getName());
        vo.setColor(category.getColor());
        vo.setDescription(category.getDescription());
        vo.setSortOrder(category.getSortOrder());
        vo.setEnabled(category.getEnabled());
        vo.setNewsCount(newsCount);
        vo.setSourceCount(sourceCount);
        return vo;
    }
}
