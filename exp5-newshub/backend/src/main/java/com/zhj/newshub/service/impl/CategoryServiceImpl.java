package com.zhj.newshub.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.zhj.newshub.common.BizException;
import com.zhj.newshub.common.ResultCode;
import com.zhj.newshub.dto.request.CategorySaveRequest;
import com.zhj.newshub.dto.response.CategoryStatVO;
import com.zhj.newshub.dto.response.CategoryVO;
import com.zhj.newshub.entity.NewsCategory;
import com.zhj.newshub.mapper.NewsCategoryMapper;
import com.zhj.newshub.mapper.NewsMapper;
import com.zhj.newshub.service.CategoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CategoryServiceImpl implements CategoryService {

    private final NewsCategoryMapper categoryMapper;
    private final NewsMapper newsMapper;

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
        return toVO(category, 0L);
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
        return toVO(category, 0L);
    }

    private List<CategoryVO> list(boolean includeDisabled) {
        List<NewsCategory> categories = categoryMapper.selectList(new LambdaQueryWrapper<NewsCategory>()
                .eq(!includeDisabled, NewsCategory::getEnabled, 1)
                .orderByAsc(NewsCategory::getSortOrder)
                .orderByAsc(NewsCategory::getId));
        Map<Long, Long> counts = newsMapper.countByCategory().stream()
                .collect(Collectors.toMap(CategoryStatVO::getCategoryId, CategoryStatVO::getCount));
        return categories.stream()
                .map(category -> toVO(category, counts.getOrDefault(category.getId(), 0L)))
                .toList();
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

    private CategoryVO toVO(NewsCategory category, Long count) {
        CategoryVO vo = new CategoryVO();
        vo.setId(category.getId());
        vo.setCode(category.getCode());
        vo.setName(category.getName());
        vo.setColor(category.getColor());
        vo.setDescription(category.getDescription());
        vo.setSortOrder(category.getSortOrder());
        vo.setEnabled(category.getEnabled());
        vo.setNewsCount(count);
        return vo;
    }
}
