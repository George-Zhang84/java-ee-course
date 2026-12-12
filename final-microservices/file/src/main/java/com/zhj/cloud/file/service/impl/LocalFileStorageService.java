package com.zhj.cloud.file.service.impl;

import com.zhj.cloud.common.exception.BizException;
import com.zhj.cloud.common.result.ResultCode;
import com.zhj.cloud.file.config.FileProperties;
import com.zhj.cloud.file.service.FileStorageService;
import com.zhj.cloud.file.service.StoredFile;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * @brief 本地磁盘存储实现
 *
 * 安全措施（与实验四一致，并补充路径校验）：
 * <ol>
 *   <li>扩展名白名单：只允许 jpg/jpeg/png/gif/webp；</li>
 *   <li>MIME 白名单：防止把 .ps1 改名成 .png 上传；</li>
 *   <li>大小限制：默认 5MB；</li>
 *   <li>文件名用 UUID，杜绝用户可控路径与重名覆盖；</li>
 *   <li>按 yyyy/MM/dd 分目录，单目录文件数可控；</li>
 *   <li>删除时 {@code normalize + startsWith(root)} 校验，防 {@code ../} 路径穿越；</li>
 *   <li>删除时校验归属：上传时把上传者 id 写到 owner 目录，只有本人或管理员能删。</li>
 * </ol>
 *
 * <p><b>归属记录</b>：文件服务没有数据库，归属信息写在与存储根目录<b>同级</b>的
 * {@code <根目录名>.owners/} 下（与图片同相对路径，后缀 {@code .owner}）。
 * 放在根目录之外是为了不被 {@code /uploads/**} 静态映射公开出去。
 * 没有归属记录的历史文件（种子数据）只有管理员能删。
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Slf4j
@Service
public class LocalFileStorageService implements FileStorageService {

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("jpg", "jpeg", "png", "gif", "webp");

    private static final Set<String> ALLOWED_MIME_TYPES = Set.of(
            "image/jpeg", "image/png", "image/gif", "image/webp");

    private static final DateTimeFormatter DATE_DIR = DateTimeFormatter.ofPattern("yyyy/MM/dd");

    private final FileProperties properties;

    private static final String OWNER_SUFFIX = ".owner";

    private final Path root;

    /** @brief 归属记录目录（与 root 同级，不在静态映射范围内） */
    private final Path ownerRoot;

    public LocalFileStorageService(FileProperties properties) throws IOException {
        this.properties = properties;
        this.root = Paths.get(properties.getUploadDir()).toAbsolutePath().normalize();
        this.ownerRoot = root.resolveSibling(root.getFileName() + ".owners").normalize();
        Files.createDirectories(root);
        Files.createDirectories(ownerRoot);
        log.info("文件存储根目录：{} 归属记录目录：{}", root, ownerRoot);
    }

    @Override
    public StoredFile store(MultipartFile file, Long uploaderId) {
        if (uploaderId == null) {
            throw new BizException(ResultCode.UNAUTHORIZED, "请先登录");
        }
        if (file == null || file.isEmpty()) {
            throw new BizException(ResultCode.UPLOAD_REJECTED, "上传文件不能为空");
        }
        long maxBytes = properties.getMaxSizeMb() * 1024L * 1024L;
        if (file.getSize() > maxBytes) {
            throw new BizException(ResultCode.UPLOAD_REJECTED,
                    "文件大小不能超过 " + properties.getMaxSizeMb() + "MB");
        }

        String extension = extensionOf(file.getOriginalFilename());
        if (!ALLOWED_EXTENSIONS.contains(extension)) {
            throw new BizException(ResultCode.UPLOAD_REJECTED, "仅支持 jpg/jpeg/png/gif/webp 图片");
        }
        String contentType = file.getContentType();
        if (contentType == null || !ALLOWED_MIME_TYPES.contains(contentType.toLowerCase(Locale.ROOT))) {
            throw new BizException(ResultCode.UPLOAD_REJECTED, "文件类型不被允许");
        }
        // 客户端声明的扩展名与 MIME 都可以伪造，必须再校验文件头（魔数）
        if (!isRealImage(file)) {
            throw new BizException(ResultCode.UPLOAD_REJECTED, "文件内容不是有效的图片");
        }

        String datePath = LocalDate.now().format(DATE_DIR);
        String filename = UUID.randomUUID().toString().replace("-", "") + "." + extension;
        Path directory = root.resolve(datePath).normalize();
        try {
            Files.createDirectories(directory);
            Path target = directory.resolve(filename);
            file.transferTo(target);
            Path ownerFile = ownerRoot.resolve(datePath).resolve(filename + OWNER_SUFFIX);
            Files.createDirectories(ownerFile.getParent());
            Files.writeString(ownerFile, String.valueOf(uploaderId), StandardCharsets.UTF_8);
            String url = properties.getUrlPrefix() + "/" + datePath + "/" + filename;
            log.info("文件已保存 url={} size={}B", url, file.getSize());
            return new StoredFile(url, filename, file.getSize());
        } catch (IOException ex) {
            log.error("文件写入失败", ex);
            throw new BizException(ResultCode.SYSTEM_ERROR, "文件保存失败，请稍后重试");
        }
    }

    @Override
    public void delete(String url, Long operatorId, boolean admin) {
        if (url == null || !url.startsWith(properties.getUrlPrefix() + "/")) {
            throw new BizException(ResultCode.PARAM_ERROR, "非法的文件地址");
        }
        String relative = url.substring((properties.getUrlPrefix() + "/").length());
        Path target = root.resolve(relative).normalize();
        // 防路径穿越：解析后的绝对路径必须仍在存储根目录内，且不能是根目录本身
        if (relative.isBlank() || !target.startsWith(root) || target.equals(root)) {
            throw new BizException(ResultCode.PARAM_ERROR, "非法的文件地址");
        }
        if (Files.isDirectory(target)) {
            throw new BizException(ResultCode.PARAM_ERROR, "非法的文件地址");
        }
        Path ownerFile = ownerRoot.resolve(root.relativize(target).toString() + OWNER_SUFFIX).normalize();
        Long owner = readOwner(ownerFile);
        boolean isOwner = owner != null && owner.equals(operatorId);
        if (!isOwner && !admin) {
            log.warn("拒绝删除他人文件 url={} owner={} operator={}", url, owner, operatorId);
            throw new BizException(ResultCode.FORBIDDEN, "只能删除自己上传的文件");
        }
        try {
            boolean deleted = Files.deleteIfExists(target);
            Files.deleteIfExists(ownerFile);
            log.info("文件删除 url={} deleted={} operator={}", url, deleted, operatorId);
        } catch (IOException ex) {
            log.warn("文件删除失败 url={}：{}", url, ex.getMessage());
        }
    }

    /**
     * @brief 读取文件归属记录
     * @param ownerFile 归属记录文件
     * @return 上传者 id；无记录或格式错误返回 null
     */
    private Long readOwner(Path ownerFile) {
        if (!ownerFile.startsWith(ownerRoot) || !Files.isRegularFile(ownerFile)) {
            return null;
        }
        try {
            return Long.valueOf(Files.readString(ownerFile, StandardCharsets.UTF_8).trim());
        } catch (IOException | NumberFormatException ex) {
            log.warn("归属记录读取失败 file={}：{}", ownerFile, ex.getMessage());
            return null;
        }
    }

    /**
     * @brief 校验文件头是否为真实图片
     *
     * 防的是"改扩展名 + 伪造 Content-Type"绕过：把 .ps1 改名 .png 并声明 image/png，
     * 前两道校验都会放行，只有读文件头才能识别。
     *
     * @param file 上传文件
     * @return 是有效图片返回 true
     */
    private boolean isRealImage(MultipartFile file) {
        byte[] header = new byte[12];
        int read;
        try (var in = file.getInputStream()) {
            read = in.read(header);
        } catch (IOException ex) {
            return false;
        }
        if (read < 4) {
            return false;
        }
        // PNG: 89 50 4E 47
        if ((header[0] & 0xFF) == 0x89 && header[1] == 0x50 && header[2] == 0x4E && header[3] == 0x47) {
            return true;
        }
        // JPEG: FF D8 FF
        if ((header[0] & 0xFF) == 0xFF && (header[1] & 0xFF) == 0xD8 && (header[2] & 0xFF) == 0xFF) {
            return true;
        }
        // GIF: 47 49 46 38
        if (header[0] == 0x47 && header[1] == 0x49 && header[2] == 0x46 && header[3] == 0x38) {
            return true;
        }
        // WEBP: RIFF....WEBP
        return read >= 12
                && header[0] == 0x52 && header[1] == 0x49 && header[2] == 0x46 && header[3] == 0x46
                && header[8] == 0x57 && header[9] == 0x45 && header[10] == 0x42 && header[11] == 0x50;
    }

    /**
     * @brief 提取小写扩展名
     * @param filename 原始文件名
     * @return 扩展名，无扩展名返回空串
     */
    private String extensionOf(String filename) {
        if (filename == null) {
            return "";
        }
        int dot = filename.lastIndexOf('.');
        if (dot < 0 || dot == filename.length() - 1) {
            return "";
        }
        return filename.substring(dot + 1).toLowerCase(Locale.ROOT);
    }
}
