package com.zhj.cloud.product.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.zhj.cloud.common.exception.BizException;
import com.zhj.cloud.common.result.PageResult;
import com.zhj.cloud.common.result.ResultCode;
import com.zhj.cloud.common.security.LoginUser;
import com.zhj.cloud.common.security.UserContext;
import com.zhj.cloud.product.dto.CategoryResponse;
import com.zhj.cloud.product.dto.ProductAuditRequest;
import com.zhj.cloud.product.dto.ProductCreateRequest;
import com.zhj.cloud.product.dto.ProductDetailResponse;
import com.zhj.cloud.product.dto.ProductListResponse;
import com.zhj.cloud.product.dto.ProductQuery;
import com.zhj.cloud.product.dto.ProductUpdateRequest;
import com.zhj.cloud.product.dto.UserBrief;
import com.zhj.cloud.product.entity.Category;
import com.zhj.cloud.product.entity.Favorite;
import com.zhj.cloud.product.entity.Product;
import com.zhj.cloud.product.entity.ProductImage;
import com.zhj.cloud.product.mapper.CategoryMapper;
import com.zhj.cloud.product.mapper.FavoriteMapper;
import com.zhj.cloud.product.mapper.ProductImageMapper;
import com.zhj.cloud.product.mapper.ProductMapper;
import com.zhj.cloud.product.service.ProductService;
import com.zhj.cloud.product.support.ProductAssembler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * @brief 商品服务实现
 *
 * 三条贯穿全文的规则：
 * <ol>
 *   <li><b>纵向权限</b>由 {@code @RequirePermission} 在 Controller 层控制；</li>
 *   <li><b>横向权限</b>（只能改自己的商品）由本类 {@code getOwnedProduct} 强制校验；</li>
 *   <li><b>状态流转</b>全部用 CAS 条件更新，非法流转直接拒绝，不做"先查后改"。</li>
 * </ol>
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProductServiceImpl implements ProductService {

    private static final String STATUS_PENDING = "PENDING";
    private static final String STATUS_ON_SALE = "ON_SALE";
    private static final String STATUS_LOCKED = "LOCKED";
    private static final String STATUS_SOLD = "SOLD";
    private static final String STATUS_REJECTED = "REJECTED";
    private static final String STATUS_OFF_SHELF = "OFF_SHELF";

    private final ProductMapper productMapper;
    private final CategoryMapper categoryMapper;
    private final ProductImageMapper imageMapper;
    private final FavoriteMapper favoriteMapper;
    private final ProductAssembler assembler;

    /** @brief 浏览量防刷：同一访客对同一商品 30 分钟只计一次 */
    private final Cache<String, Boolean> viewCache = Caffeine.newBuilder()
            .expireAfterWrite(30, TimeUnit.MINUTES)
            .maximumSize(50_000)
            .build();

    @Override
    public PageResult<ProductListResponse> pagePublic(ProductQuery query) {
        var wrapper = Wrappers.<Product>lambdaQuery().eq(Product::getStatus, STATUS_ON_SALE);
        applyFilters(wrapper, query);
        return doPage(wrapper, query);
    }

    @Override
    public PageResult<ProductListResponse> pageMine(ProductQuery query) {
        Long userId = requireUserId();
        var wrapper = Wrappers.<Product>lambdaQuery().eq(Product::getSellerId, userId);
        if (query.getStatus() != null && !query.getStatus().isBlank()) {
            wrapper.eq(Product::getStatus, query.getStatus());
        }
        applyFilters(wrapper, query);
        return doPage(wrapper, query);
    }

    @Override
    public PageResult<ProductListResponse> pageAdmin(String status, int page, int size) {
        var wrapper = Wrappers.<Product>lambdaQuery();
        if (status != null && !status.isBlank()) {
            wrapper.eq(Product::getStatus, status);
        }
        wrapper.orderByDesc(Product::getCreateTime);
        int pageNo = Math.max(page, 1);
        int pageSize = size < 1 ? 10 : Math.min(size, 50);
        Page<Product> result = productMapper.selectPage(new Page<>(pageNo, pageSize), wrapper);
        return PageResult.of(assembler.toListResponses(result.getRecords()), result.getTotal(), pageNo, pageSize);
    }

    @Override
    public ProductDetailResponse detail(Long id) {
        Product product = productMapper.selectById(id);
        if (product == null) {
            throw new BizException(ResultCode.NOT_FOUND, "商品不存在或已下架");
        }
        LoginUser user = UserContext.get();
        boolean owner = user != null && user.getUserId() != null
                && user.getUserId().equals(product.getSellerId());
        boolean admin = isAdmin(user);

        // 在售、交易中、已售出对所有人可见（买家下单后仍能回看商品）；
        // 待审核、被驳回、已下架只对卖家本人与管理员可见，其余一律 404（不泄露"存在但被隐藏"）
        if (!isPubliclyVisible(product.getStatus()) && !owner && !admin) {
            throw new BizException(ResultCode.NOT_FOUND, "商品不存在或已下架");
        }

        int views = product.getViews() == null ? 0 : product.getViews();
        if (!owner && shouldCountView(id, user)) {
            productMapper.incrementViews(id);
            views += 1;
        }

        List<String> images = imageMapper.selectList(Wrappers.<ProductImage>lambdaQuery()
                        .eq(ProductImage::getProductId, id)
                        .orderByAsc(ProductImage::getSort))
                .stream().map(ProductImage::getUrl).toList();

        UserBrief seller = assembler.loadUser(product.getSellerId());
        boolean favorited = user != null && user.getUserId() != null
                && favoriteMapper.selectCount(Wrappers.<Favorite>lambdaQuery()
                        .eq(Favorite::getUserId, user.getUserId())
                        .eq(Favorite::getProductId, id)) > 0;

        ProductDetailResponse response = ProductDetailResponse.builder()
                .id(product.getId())
                .title(product.getTitle())
                .description(product.getDescription())
                .price(product.getPrice())
                .allowBargain(product.getAllowBargain())
                .conditionLevel(product.getConditionLevel())
                .location(product.getLocation())
                .coverUrl(product.getCoverUrl())
                .images(images)
                .categoryId(product.getCategoryId())
                .sellerId(product.getSellerId())
                .sellerNickname(seller == null ? null : seller.getNickname())
                .sellerAvatar(seller == null ? null : seller.getAvatar())
                .sellerCreditScore(seller == null ? null : seller.getCreditScore())
                .status(product.getStatus())
                .statusText(ProductAssembler.statusText(product.getStatus()))
                .views(views)
                .createTime(product.getCreateTime())
                .favorited(favorited)
                .owner(owner)
                .build();

        // 底价只对卖家本人与管理员可见
        if (owner || admin) {
            response.setMinPrice(product.getMinPrice());
            response.setAuditRemark(product.getAuditRemark());
        }
        Category category = categoryMapper.selectById(product.getCategoryId());
        response.setCategoryName(category == null ? null : category.getName());
        return response;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(ProductCreateRequest request) {
        Long userId = requireUserId();
        Product product = new Product();
        product.setSellerId(userId);
        product.setCategoryId(request.getCategoryId());
        product.setTitle(request.getTitle().trim());
        product.setDescription(request.getDescription());
        product.setPrice(request.getPrice());
        product.setMinPrice(request.getMinPrice());
        product.setAllowBargain(request.getAllowBargain() == null ? 1 : request.getAllowBargain());
        product.setConditionLevel(request.getConditionLevel() == null ? "99新" : request.getConditionLevel());
        product.setLocation(request.getLocation());
        product.setStatus(STATUS_PENDING);
        product.setViews(0);
        product.setDeleted(0);
        productMapper.insert(product);

        saveImages(product.getId(), request.getImages());
        log.info("商品发布 seller={} productId={} title={}", userId, product.getId(), product.getTitle());
        return product.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, ProductUpdateRequest request) {
        Product product = getOwnedProduct(id);
        if (STATUS_SOLD.equals(product.getStatus()) || STATUS_LOCKED.equals(product.getStatus())) {
            throw new BizException(ResultCode.STATE_CONFLICT, "已售出或已锁定的商品不能编辑");
        }
        product.setTitle(request.getTitle().trim());
        product.setCategoryId(request.getCategoryId());
        product.setPrice(request.getPrice());
        product.setMinPrice(request.getMinPrice());
        if (request.getAllowBargain() != null) {
            product.setAllowBargain(request.getAllowBargain());
        }
        if (request.getConditionLevel() != null) {
            product.setConditionLevel(request.getConditionLevel());
        }
        product.setLocation(request.getLocation());
        product.setDescription(request.getDescription());
        // 编辑后重新进入待审核，避免"改完标题/价格绕过审核"
        if (STATUS_ON_SALE.equals(product.getStatus()) || STATUS_REJECTED.equals(product.getStatus())) {
            product.setStatus(STATUS_PENDING);
            product.setAuditRemark(null);
        }
        productMapper.updateById(product);
        saveImages(id, request.getImages());
    }

    @Override
    public void changeStatus(Long id, String status) {
        Product product = getOwnedProduct(id);
        if (STATUS_ON_SALE.equals(status)) {
            if (STATUS_PENDING.equals(product.getStatus())) {
                throw new BizException(ResultCode.STATE_CONFLICT, "待审核商品不能直接上架");
            }
            if (!STATUS_OFF_SHELF.equals(product.getStatus())) {
                throw new BizException(ResultCode.STATE_CONFLICT, "只有已下架的商品可以重新上架");
            }
        } else if (STATUS_OFF_SHELF.equals(status)) {
            if (!STATUS_ON_SALE.equals(product.getStatus())) {
                throw new BizException(ResultCode.STATE_CONFLICT, "只有在售商品可以下架");
            }
        } else {
            throw new BizException(ResultCode.PARAM_ERROR, "不支持的状态：" + status);
        }
        productMapper.update(null, Wrappers.<Product>lambdaUpdate()
                .set(Product::getStatus, status)
                .eq(Product::getId, id)
                .eq(Product::getStatus, product.getStatus()));
    }

    @Override
    public void delete(Long id) {
        Product product = getOwnedProduct(id);
        if (STATUS_LOCKED.equals(product.getStatus())) {
            throw new BizException(ResultCode.STATE_CONFLICT, "商品有进行中的订单，不能删除");
        }
        productMapper.deleteById(id);
        imageMapper.delete(Wrappers.<ProductImage>lambdaQuery().eq(ProductImage::getProductId, id));
        favoriteMapper.delete(Wrappers.<Favorite>lambdaQuery().eq(Favorite::getProductId, id));
    }

    @Override
    public void audit(Long id, ProductAuditRequest request) {
        Product product = productMapper.selectById(id);
        if (product == null) {
            throw new BizException(ResultCode.NOT_FOUND, "商品不存在");
        }
        if (!STATUS_PENDING.equals(product.getStatus())) {
            throw new BizException(ResultCode.STATE_CONFLICT, "只有待审核商品可以审核");
        }
        boolean approved = Boolean.TRUE.equals(request.getApproved());
        if (!approved && (request.getRemark() == null || request.getRemark().isBlank())) {
            throw new BizException(ResultCode.PARAM_ERROR, "驳回时必须填写审核意见");
        }
        productMapper.update(null, Wrappers.<Product>lambdaUpdate()
                .set(Product::getStatus, approved ? STATUS_ON_SALE : STATUS_REJECTED)
                .set(Product::getAuditRemark, request.getRemark())
                .eq(Product::getId, id)
                .eq(Product::getStatus, STATUS_PENDING));
    }

    @Override
    public void forceOffline(Long id) {
        Product product = productMapper.selectById(id);
        if (product == null) {
            throw new BizException(ResultCode.NOT_FOUND, "商品不存在");
        }
        if (!STATUS_ON_SALE.equals(product.getStatus()) && !STATUS_PENDING.equals(product.getStatus())) {
            throw new BizException(ResultCode.STATE_CONFLICT, "当前状态不支持强制下架");
        }
        // 条件更新：读到的状态与写入时必须一致，防止把刚被下单锁定（LOCKED）的商品强行下架
        int rows = productMapper.update(null, Wrappers.<Product>lambdaUpdate()
                .set(Product::getStatus, STATUS_OFF_SHELF)
                .set(Product::getAuditRemark, "管理员强制下架")
                .eq(Product::getId, id)
                .eq(Product::getStatus, product.getStatus()));
        if (rows == 0) {
            throw new BizException(ResultCode.STATE_CONFLICT, "商品状态已变更，请刷新后重试");
        }
    }

    @Override
    public List<CategoryResponse> listCategories() {
        return categoryMapper.selectList(Wrappers.<Category>lambdaQuery()
                        .eq(Category::getStatus, 1)
                        .orderByAsc(Category::getSort))
                .stream().map(CategoryResponse::of).toList();
    }

    @Override
    public boolean lock(Long id) {
        return productMapper.lock(id) > 0;
    }

    @Override
    public boolean unlock(Long id) {
        return productMapper.unlock(id) > 0;
    }

    @Override
    public boolean markSold(Long id) {
        return productMapper.markSold(id) > 0;
    }

    /**
     * @brief 应用通用筛选条件
     * @param wrapper 查询条件
     * @param query 前端查询参数
     */
    private void applyFilters(LambdaQueryWrapper<Product> wrapper, ProductQuery query) {
        if (query.getKeyword() != null && !query.getKeyword().isBlank()) {
            wrapper.like(Product::getTitle, query.getKeyword().trim());
        }
        if (query.getCategoryId() != null) {
            wrapper.eq(Product::getCategoryId, query.getCategoryId());
        }
        if (query.getMinPrice() != null) {
            wrapper.ge(Product::getPrice, query.getMinPrice());
        }
        if (query.getMaxPrice() != null) {
            wrapper.le(Product::getPrice, query.getMaxPrice());
        }
        // 排序字段白名单，杜绝把前端参数拼进 SQL
        String sort = query.getSort() == null ? "" : query.getSort();
        switch (sort) {
            case "price_asc" -> wrapper.orderByAsc(Product::getPrice);
            case "price_desc" -> wrapper.orderByDesc(Product::getPrice);
            case "views" -> wrapper.orderByDesc(Product::getViews);
            default -> wrapper.orderByDesc(Product::getCreateTime);
        }
    }

    /**
     * @brief 执行分页并组装响应
     * @param wrapper 查询条件
     * @param query 原始查询
     * @return 分页结果
     */
    private PageResult<ProductListResponse> doPage(LambdaQueryWrapper<Product> wrapper, ProductQuery query) {
        int pageNo = query.getPage() == null || query.getPage() < 1 ? 1 : query.getPage();
        int pageSize = query.getSize() == null || query.getSize() < 1 ? 12 : Math.min(query.getSize(), 50);
        Page<Product> result = productMapper.selectPage(new Page<>(pageNo, pageSize), wrapper);
        return PageResult.of(assembler.toListResponses(result.getRecords()), result.getTotal(), pageNo, pageSize);
    }

    /**
     * @brief 查询并校验商品归属
     * @param id 商品 id
     * @return 商品实体
     */
    private Product getOwnedProduct(Long id) {
        Long userId = requireUserId();
        Product product = productMapper.selectById(id);
        if (product == null) {
            throw new BizException(ResultCode.NOT_FOUND, "商品不存在");
        }
        if (!userId.equals(product.getSellerId())) {
            // 与实验四保持一致：越权操作统一返回 1003，前端提示"没有权限执行该操作"
            throw new BizException(ResultCode.FORBIDDEN, "无权操作他人的商品");
        }
        return product;
    }

    /**
     * @brief 保存商品图片（先删后插）并同步封面
     * @param productId 商品 id
     * @param images 图片地址列表
     */
    private void saveImages(Long productId, List<String> images) {
        imageMapper.delete(Wrappers.<ProductImage>lambdaQuery().eq(ProductImage::getProductId, productId));
        String cover = null;
        if (images != null && !images.isEmpty()) {
            int sort = 0;
            for (String url : images) {
                if (url == null || url.isBlank()) {
                    continue;
                }
                ProductImage image = new ProductImage();
                image.setProductId(productId);
                image.setUrl(url);
                image.setSort(sort++);
                imageMapper.insert(image);
                if (cover == null) {
                    cover = url;
                }
            }
        }
        updateCover(productId, cover);
    }

    /**
     * @brief 更新封面（显式 set 以支持置空）
     * @param productId 商品 id
     * @param coverUrl 封面地址
     */
    private void updateCover(Long productId, String coverUrl) {
        productMapper.update(null, Wrappers.<Product>lambdaUpdate()
                .set(Product::getCoverUrl, coverUrl)
                .eq(Product::getId, productId));
    }

    /**
     * @brief 是否统计本次浏览
     * @param productId 商品 id
     * @param user 当前用户
     * @return 需要统计返回 true
     */
    private boolean shouldCountView(Long productId, LoginUser user) {
        String viewer = user != null && user.getUserId() != null
                ? "u" + user.getUserId()
                : "ip" + clientIp();
        String key = productId + ":" + viewer;
        if (viewCache.getIfPresent(key) != null) {
            return false;
        }
        viewCache.put(key, Boolean.TRUE);
        return true;
    }

    /**
     * @brief 取客户端 IP（网关注入的 X-Client-IP）
     * @return IP
     */
    private String clientIp() {
        var attributes = RequestContextHolder.getRequestAttributes();
        if (attributes instanceof ServletRequestAttributes servletAttributes) {
            // 只信任网关注入的 X-Client-IP；X-Forwarded-For 首段可被客户端伪造
            String ip = servletAttributes.getRequest()
                    .getHeader(com.zhj.cloud.common.constant.SecurityHeaders.CLIENT_IP);
            if (ip != null && !ip.isBlank()) {
                return ip.trim();
            }
            return servletAttributes.getRequest().getRemoteAddr();
        }
        return "unknown";
    }

    /**
     * @brief 是否管理员
     * @param user 当前用户
     * @return 管理员返回 true
     */
    private boolean isAdmin(LoginUser user) {
        return user != null && (user.hasRole("ADMIN") || user.hasRole("SUPER_ADMIN"));
    }

    /**
     * @brief 商品详情是否对任意访客公开
     *
     * <p>在售、交易中、已售出都是通过审核的公开商品，展示它们不泄露隐私；
     * 待审核、被驳回、已下架属于卖家私有状态，不公开。
     *
     * @param status 商品状态
     * @return 公开返回 true
     */
    private boolean isPubliclyVisible(String status) {
        return STATUS_ON_SALE.equals(status) || STATUS_LOCKED.equals(status) || STATUS_SOLD.equals(status);
    }

    /**
     * @brief 取当前用户 id，未登录抛异常
     * @return 用户 id
     */
    private Long requireUserId() {
        Long userId = UserContext.userId();
        if (userId == null) {
            throw new BizException(ResultCode.UNAUTHORIZED);
        }
        return userId;
    }
}
