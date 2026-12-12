package com.zhj.cloud.file.service;

import org.springframework.web.multipart.MultipartFile;

/**
 * @brief 文件存储服务
 *
 * 抽象出来是为了让存储后端可替换：当前是本地磁盘，后续换 MinIO/OSS 只需新增实现类，
 * 上传接口与业务服务完全不用改。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
public interface FileStorageService {

    /**
     * @brief 保存文件，并记录上传者
     * @param file 上传的文件
     * @param uploaderId 上传者用户 id
     * @return 存储结果
     */
    StoredFile store(MultipartFile file, Long uploaderId);

    /**
     * @brief 删除文件：仅上传者本人或管理员可删
     * @param url 上传时返回的 URL
     * @param operatorId 操作者用户 id
     * @param admin 操作者是否管理员
     */
    void delete(String url, Long operatorId, boolean admin);
}
