package com.zhj.newshub.service.impl;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.zhj.newshub.common.BizException;
import com.zhj.newshub.entity.NewsCategory;
import com.zhj.newshub.mapper.NewsCategoryMapper;
import com.zhj.newshub.mapper.NewsMapper;
import com.zhj.newshub.mapper.NewsSourceMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CategoryServiceImplTest {

    @Mock
    private NewsCategoryMapper categoryMapper;
    @Mock
    private NewsMapper newsMapper;
    @Mock
    private NewsSourceMapper sourceMapper;
    @InjectMocks
    private CategoryServiceImpl categoryService;

    @Test
    void deletesCategoryWhenNoReferences() {
        NewsCategory category = category(5L);
        when(categoryMapper.selectById(5L)).thenReturn(category);
        when(newsMapper.selectCount(any(Wrapper.class))).thenReturn(0L);
        when(sourceMapper.selectCount(any(Wrapper.class))).thenReturn(0L);
        when(categoryMapper.deleteIfUnreferenced(5L)).thenReturn(1);

        categoryService.delete(5L);

        verify(categoryMapper).deleteIfUnreferenced(5L);
    }

    @Test
    void rejectsCategoryReferencedByNews() {
        when(categoryMapper.selectById(5L)).thenReturn(category(5L));
        when(newsMapper.selectCount(any(Wrapper.class))).thenReturn(43L);
        when(sourceMapper.selectCount(any(Wrapper.class))).thenReturn(0L);

        assertThatThrownBy(() -> categoryService.delete(5L))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("43 条新闻");
        verify(categoryMapper, never()).deleteIfUnreferenced(5L);
    }

    @Test
    void rejectsCategoryReferencedBySource() {
        when(categoryMapper.selectById(5L)).thenReturn(category(5L));
        when(newsMapper.selectCount(any(Wrapper.class))).thenReturn(0L);
        when(sourceMapper.selectCount(any(Wrapper.class))).thenReturn(1L);

        assertThatThrownBy(() -> categoryService.delete(5L))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("1 个新闻源");
        verify(categoryMapper, never()).deleteIfUnreferenced(5L);
    }

    @Test
    void reportsConflictWhenConditionalDeleteLosesRace() {
        when(categoryMapper.selectById(5L)).thenReturn(category(5L));
        when(newsMapper.selectCount(any(Wrapper.class))).thenReturn(0L);
        when(sourceMapper.selectCount(any(Wrapper.class))).thenReturn(0L);
        when(categoryMapper.deleteIfUnreferenced(5L)).thenReturn(0);

        assertThatThrownBy(() -> categoryService.delete(5L))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("仍被引用");
    }

    private NewsCategory category(Long id) {
        NewsCategory category = new NewsCategory();
        category.setId(id);
        category.setCode("cs");
        category.setName("计算机学院");
        return category;
    }
}
