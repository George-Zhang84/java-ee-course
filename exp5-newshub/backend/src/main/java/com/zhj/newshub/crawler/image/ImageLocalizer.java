package com.zhj.newshub.crawler.image;

import com.zhj.newshub.config.NewsHubProperties;
import com.zhj.newshub.config.StoragePathResolver;
import com.zhj.newshub.crawler.fetch.BinaryPage;
import com.zhj.newshub.crawler.fetch.HostRateLimiter;
import com.zhj.newshub.crawler.fetch.HttpPageFetcher;
import com.zhj.newshub.crawler.fetch.UrlNormalizer;
import com.zhj.newshub.entity.NewsImage;
import com.zhj.newshub.mapper.NewsImageMapper;
import lombok.extern.slf4j.Slf4j;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Component;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * 图片本地化：把正文图片下载到本机、压缩后改写为 /uploads/news/... 地址。
 *
 * <p>这样做的价值：源站图片外链失效/防盗链时新闻仍能正常展示；
 * 同一张图片按 URL MD5 只存一份；失败时保留原链，不影响新闻入库。
 */
@Slf4j
@Component
public class ImageLocalizer {

    private final NewsHubProperties properties;
    private final StoragePathResolver storagePathResolver;
    private final HttpPageFetcher fetcher;
    private final HostRateLimiter rateLimiter;
    private final NewsImageMapper newsImageMapper;
    private final Executor imageExecutor;
    /** 进程内已下载过的图片，减少重复请求 */
    private final Map<String, String> localCache = new ConcurrentHashMap<>();

    public ImageLocalizer(NewsHubProperties properties,
                          StoragePathResolver storagePathResolver,
                          HttpPageFetcher fetcher,
                          HostRateLimiter rateLimiter,
                          NewsImageMapper newsImageMapper,
                          @Qualifier("crawlImageExecutor") Executor imageExecutor) {
        this.properties = properties;
        this.storagePathResolver = storagePathResolver;
        this.fetcher = fetcher;
        this.rateLimiter = rateLimiter;
        this.newsImageMapper = newsImageMapper;
        this.imageExecutor = imageExecutor;
    }

    public LocalizedResult localize(String contentHtml, List<String> imageUrls) {
        LocalizedResult result = new LocalizedResult();
        result.setContentHtml(contentHtml);
        if (!properties.getCrawl().isImageLocalize() || imageUrls == null || imageUrls.isEmpty()) {
            return result;
        }
        int limit = Math.min(properties.getCrawl().getMaxImagesPerArticle(), imageUrls.size());
        List<String> targets = imageUrls.subList(0, limit);
        List<CompletableFuture<LocalizedImage>> futures = new ArrayList<>();
        for (String url : targets) {
            futures.add(CompletableFuture.supplyAsync(() -> localizeOne(url), imageExecutor));
        }

        List<LocalizedImage> images = new ArrayList<>();
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(60);
        for (CompletableFuture<LocalizedImage> future : futures) {
            try {
                long remaining = deadline - System.nanoTime();
                if (remaining <= 0) {
                    future.cancel(true);
                    continue;
                }
                images.add(future.get(remaining, TimeUnit.NANOSECONDS));
            } catch (TimeoutException e) {
                future.cancel(true);
                log.warn("图片本地化超时，保留原链");
            } catch (Exception e) {
                log.warn("图片本地化异常: {}", e.getMessage());
            }
        }
        result.setImages(images);

        Map<String, String> mapping = new ConcurrentHashMap<>();
        String cover = null;
        int success = 0;
        for (LocalizedImage image : images) {
            if (image.isSuccess()) {
                mapping.put(image.getOriginUrl(), image.getLocalPath());
                if (cover == null) {
                    cover = image.getLocalPath();
                }
                success++;
            }
        }
        result.setLocalizedCount(success);
        result.setCoverImage(cover);

        if (!mapping.isEmpty()) {
            Document doc = Jsoup.parseBodyFragment(contentHtml);
            doc.outputSettings().prettyPrint(false);
            for (Element img : doc.select("img[src]")) {
                String local = mapping.get(img.attr("src"));
                if (local != null) {
                    img.attr("src", local);
                    img.removeAttr("srcset");
                }
            }
            result.setContentHtml(doc.body().html());
        }
        return result;
    }

    /**
     * 新闻入库后写图片记录；url_md5 唯一，多篇文章引用同一张图只留一条。
     */
    public void persistRecords(Long newsId, List<LocalizedImage> images) {
        if (newsId == null || images == null) {
            return;
        }
        for (LocalizedImage image : images) {
            if (!image.isSuccess()) {
                continue;
            }
            NewsImage record = new NewsImage();
            record.setNewsId(newsId);
            record.setOriginUrl(truncate(image.getOriginUrl(), 1000));
            record.setUrlMd5(UrlNormalizer.md5(image.getOriginUrl()));
            record.setLocalPath(image.getLocalPath());
            record.setFileSize(image.getSize());
            record.setContentType(image.getContentType());
            record.setStatus(1);
            record.setCreatedAt(LocalDateTime.now());
            try {
                newsImageMapper.insert(record);
            } catch (DuplicateKeyException e) {
                log.debug("图片记录已存在，跳过: {}", image.getOriginUrl());
            } catch (Exception e) {
                log.warn("图片记录写入失败: {}", e.getMessage());
            }
        }
    }

    private LocalizedImage localizeOne(String url) {
        LocalizedImage image = new LocalizedImage();
        image.setOriginUrl(url);
        try {
            String cached = localCache.get(url);
            if (cached != null) {
                image.setLocalPath(cached);
                image.setSuccess(true);
                return image;
            }
            String md5 = UrlNormalizer.md5(url);
            String month = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMM"));
            Path root = storagePathResolver.getImageStoreDir();
            Path dir = root.resolve(month);
            Files.createDirectories(dir);

            // 同一张图可能以 jpg/jpeg 两种后缀存在，先按 md5 找已有文件
            Path existing = findExisting(dir, md5);
            if (existing != null) {
                String existingPath = properties.getCrawl().getImageUrlPrefix() + "/" + month + "/" + existing.getFileName();
                image.setLocalPath(existingPath);
                image.setSize(Files.size(existing));
                image.setSuccess(true);
                localCache.put(url, existingPath);
                return image;
            }

            rateLimiter.acquireAsset(url, properties.getCrawl().getAssetQps());
            BinaryPage page = fetcher.fetchBinaryWithRetry(url);
            String contentType = normalizeContentType(page.contentType(), page.body());
            if (contentType == null) {
                throw new IllegalStateException("不是受支持的图片类型: " + page.contentType());
            }
            if (page.body().length > properties.getCrawl().getImageMaxBytes()) {
                throw new IllegalStateException("图片超过大小上限: " + page.body().length);
            }
            String ext = extensionFromContentType(contentType);
            Path target = dir.resolve(md5 + "." + ext);
            String urlPath = properties.getCrawl().getImageUrlPrefix() + "/" + month + "/" + md5 + "." + ext;

            byte[] data = compress(page.body(), contentType);
            writeAtomically(dir, target, data);
            image.setLocalPath(urlPath);
            image.setSize(data.length);
            image.setContentType(contentType);
            image.setSuccess(true);
            localCache.put(url, urlPath);
            return image;
        } catch (Exception e) {
            image.setSuccess(false);
            image.setError(e.getMessage());
            log.debug("图片本地化失败 url={} reason={}", url, e.getMessage());
            return image;
        }
    }

    private void writeAtomically(Path dir, Path target, byte[] data) throws Exception {
        Path temp = Files.createTempFile(dir, "img-", ".tmp");
        Files.write(temp, data);
        try {
            Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private byte[] compress(byte[] original, String contentType) {
        if (!("image/jpeg".equals(contentType) || "image/png".equals(contentType))) {
            return original;
        }
        try {
            BufferedImage source = ImageIO.read(new ByteArrayInputStream(original));
            if (source == null) {
                return original;
            }
            boolean needResize = source.getWidth() > 1400 || original.length > 600 * 1024;
            if (!needResize) {
                return original;
            }
            int targetWidth = Math.min(1280, source.getWidth());
            int targetHeight = Math.max(1, (int) Math.round(source.getHeight() * (targetWidth * 1.0 / source.getWidth())));
            boolean png = "image/png".equals(contentType);
            int imageType = png && source.getColorModel().hasAlpha()
                    ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB;
            BufferedImage target = new BufferedImage(targetWidth, targetHeight, imageType);
            Graphics2D graphics = target.createGraphics();
            try {
                graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                graphics.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
                graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                if (!png) {
                    graphics.setColor(Color.WHITE);
                    graphics.fillRect(0, 0, targetWidth, targetHeight);
                }
                graphics.drawImage(source, 0, 0, targetWidth, targetHeight, null);
            } finally {
                graphics.dispose();
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            if (png) {
                ImageIO.write(target, "png", out);
            } else {
                writeJpeg(target, out);
            }
            byte[] compressed = out.toByteArray();
            return compressed.length < original.length ? compressed : original;
        } catch (Exception e) {
            log.debug("图片压缩失败，使用原图: {}", e.getMessage());
            return original;
        }
    }

    private void writeJpeg(BufferedImage image, ByteArrayOutputStream out) throws Exception {
        Iterator<ImageWriter> writers = ImageIO.getImageWritersByFormatName("jpeg");
        if (!writers.hasNext()) {
            ImageIO.write(image, "jpg", out);
            return;
        }
        ImageWriter writer = writers.next();
        try (ImageOutputStream ios = ImageIO.createImageOutputStream(out)) {
            writer.setOutput(ios);
            ImageWriteParam param = writer.getDefaultWriteParam();
            if (param.canWriteCompressed()) {
                param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
                param.setCompressionQuality(0.82f);
            }
            writer.write(null, new IIOImage(image, null, null), param);
        } finally {
            writer.dispose();
        }
    }

    private String normalizeContentType(String headerType, byte[] body) {
        String type = headerType == null ? "" : headerType.toLowerCase(Locale.ROOT).split(";")[0].trim();
        if (type.startsWith("image/") && !type.contains("svg")) {
            return type;
        }
        String sniffed = sniff(body);
        return sniffed;
    }

    private String sniff(byte[] bytes) {
        if (bytes.length >= 3 && (bytes[0] & 0xFF) == 0xFF && (bytes[1] & 0xFF) == 0xD8) {
            return "image/jpeg";
        }
        if (bytes.length >= 8 && (bytes[0] & 0xFF) == 0x89 && bytes[1] == 'P' && bytes[2] == 'N' && bytes[3] == 'G') {
            return "image/png";
        }
        if (bytes.length >= 6 && bytes[0] == 'G' && bytes[1] == 'I' && bytes[2] == 'F') {
            return "image/gif";
        }
        if (bytes.length >= 12 && bytes[0] == 'R' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == 'F'
                && bytes[8] == 'W' && bytes[9] == 'E' && bytes[10] == 'B' && bytes[11] == 'P') {
            return "image/webp";
        }
        return null;
    }

    private String extensionFromContentType(String contentType) {
        return switch (contentType) {
            case "image/png" -> "png";
            case "image/gif" -> "gif";
            case "image/webp" -> "webp";
            default -> "jpg";
        };
    }

    private Path findExisting(Path dir, String md5) throws Exception {
        try (var stream = Files.list(dir)) {
            return stream
                    .filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().startsWith(md5 + "."))
                    .findFirst()
                    .orElse(null);
        }
    }

    private String truncate(String value, int max) {
        if (value == null) {
            return null;
        }
        return value.length() <= max ? value : value.substring(0, max);
    }
}
