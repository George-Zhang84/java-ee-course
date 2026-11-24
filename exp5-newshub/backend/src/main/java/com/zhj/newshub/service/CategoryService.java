package com.zhj.newshub.service;

import com.zhj.newshub.dto.response.CategoryVO;

import java.util.List;

public interface CategoryService {

    List<CategoryVO> listEnabled();
}
