package com.zhj.cloud.file.controller;

import com.zhj.cloud.common.result.Result;
import com.zhj.cloud.file.service.FileStorageService;
import com.zhj.cloud.file.service.StoredFile;
import com.zhj.cloud.common.security.LoginUser;
import com.zhj.cloud.common.security.UserContext;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * @brief 上传接口
 *
 * 路径与实验四一致（{@code /api/upload/image}），前端 el-upload 无需改动。
 * 访问控制：网关保证上传 / 删除必须登录，静态访问 {@code /uploads/**} 公开；
 * 删除时再按上传者校验归属，防止登录用户删掉别人的商品图片。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@RestController
@RequestMapping("/api/upload")
@RequiredArgsConstructor
public class UploadController {

    private final FileStorageService storageService;

    /**
     * @brief 上传图片
     * @param file 表单文件字段名固定为 file（与 el-upload 默认一致）
     * @return 访问地址与大小
     */
    @PostMapping("/image")
    public Result<Map<String, Object>> upload(@RequestParam("file") MultipartFile file) {
        StoredFile stored = storageService.store(file, UserContext.userId());
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("url", stored.url());
        body.put("filename", stored.filename());
        body.put("size", stored.size());
        return Result.ok(body);
    }

    /**
     * @brief 删除图片（表单移除图片时调用；仅上传者本人或管理员）
     * @param url 上传时返回的地址
     * @return 空响应
     */
    @DeleteMapping("/image")
    public Result<Void> delete(@RequestParam String url) {
        LoginUser current = UserContext.get();
        boolean admin = current != null
                && (current.hasRole("ADMIN") || current.hasRole("SUPER_ADMIN"));
        storageService.delete(url, current == null ? null : current.getUserId(), admin);
        return Result.ok();
    }
}
