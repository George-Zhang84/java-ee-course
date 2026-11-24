package com.zhj.newshub.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.zhj.newshub.dto.response.CategoryStatVO;
import com.zhj.newshub.dto.response.CategoryVO;
import com.zhj.newshub.entity.NewsCategory;
import com.zhj.newshub.mapper.NewsCategoryMapper;
import com.zhj.newshub.mapper.NewsMapper;
import com.zhj.newshub.service.CategoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CategoryServiceImpl implements CategoryService {

    private final NewsCategoryMapper categoryMapper;
    private final NewsMapper newsMapper;

    @Override
    public List<CategoryVO> listEnabled() {
        List<NewsCategory> categories = categoryMapper.selectList(new LambdaQueryWrapper<NewsCategory>()
                .eq(NewsCategory::getEnabled, 1)
                .orderByAsc(NewsCategory::getSortOrder));
        Map<Long, Long> counts = newsMapper.countByCategory().stream()
                .collect(Collectors.toMap(CategoryStatVO::getCategoryId, CategoryStatVO::getCount));
        return categories.stream().map(category -> {
            CategoryVO vo = new CategoryVO();
            vo.setId(category.getId());
            vo.setCode(category.getCode());
            vo.setName(category.getName());
            vo.setColor(category.getColor());
            vo.setDescription(category.getDescription());
            vo.setSortOrder(category.getSortOrder());
            vo.setNewsCount(counts.getOrDefault(category.getId(), 0L));
            return vo;
        }).toList();
    }
}
