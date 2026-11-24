package com.zhj.newshub.service;

import com.zhj.newshub.dto.request.SourceSaveRequest;
import com.zhj.newshub.dto.response.SourceTestVO;
import com.zhj.newshub.dto.response.SourceVO;

import java.util.List;

public interface SourceService {

    List<SourceVO> list(boolean onlyEnabled);

    SourceVO get(Long id);

    SourceVO create(SourceSaveRequest request);

    SourceVO update(Long id, SourceSaveRequest request);

    void delete(Long id);

    SourceTestVO test(Long id);

    SourceTestVO testConfig(SourceSaveRequest request);
}
