package com.zhj.cloud.file.service;

/**
 * @brief 存储结果
 *
 * @param url 对外访问地址，如 {@code /uploads/2026/12/12/abc.jpg}
 * @param filename 服务端文件名（UUID）
 * @param size 字节数
 * @author 张豪杰
 * @date 2026-12-12
 */
public record StoredFile(String url, String filename, long size) {
}
