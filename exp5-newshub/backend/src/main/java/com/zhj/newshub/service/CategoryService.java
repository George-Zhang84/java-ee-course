package com.zhj.newshub.service;

import com.zhj.newshub.dto.request.CategorySaveRequest;
import com.zhj.newshub.dto.response.CategoryVO;

import java.util.List;

public interface CategoryService {

    List<CategoryVO> listEnabled();

    List<CategoryVO> listAll();

    CategoryVO create(CategorySaveRequest request);

    CategoryVO update(Long id, CategorySaveRequest request);
}
