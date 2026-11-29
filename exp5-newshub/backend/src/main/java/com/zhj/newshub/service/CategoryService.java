package com.zhj.newshub.service;

import com.zhj.newshub.dto.request.CategorySaveRequest;
import com.zhj.newshub.dto.response.CategoryVO;

import java.util.List;

public interface CategoryService {

    List<CategoryVO> listEnabled();

    List<CategoryVO> listAll();

    CategoryVO create(CategorySaveRequest request);

    CategoryVO update(Long id, CategorySaveRequest request);

    /**
     * 仅未被新闻源/新闻引用时允许删除；有引用时由业务层拒绝。
     */
    void delete(Long id);
}
