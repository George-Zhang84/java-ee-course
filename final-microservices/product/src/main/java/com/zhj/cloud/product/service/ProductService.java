package com.zhj.cloud.product.service;

import com.zhj.cloud.common.result.PageResult;
import com.zhj.cloud.product.dto.CategoryResponse;
import com.zhj.cloud.product.dto.ProductAuditRequest;
import com.zhj.cloud.product.dto.ProductCreateRequest;
import com.zhj.cloud.product.dto.ProductDetailResponse;
import com.zhj.cloud.product.dto.ProductListResponse;
import com.zhj.cloud.product.dto.ProductQuery;
import com.zhj.cloud.product.dto.ProductUpdateRequest;

import java.util.List;

/**
 * @brief 商品服务
 *
 * @author 张豪杰
 * @date 2026-12-12
 */
public interface ProductService {

    /**
     * @brief 公开商品列表（仅 ON_SALE）
     * @param query 查询条件
     * @return 分页结果
     */
    PageResult<ProductListResponse> pagePublic(ProductQuery query);

    /**
     * @brief 我发布的商品（全部状态）
     * @param query 查询条件
     * @return 分页结果
     */
    PageResult<ProductListResponse> pageMine(ProductQuery query);

    /**
     * @brief 管理端商品列表
     * @param status 状态筛选（可空）
     * @param page 页码
     * @param size 每页条数
     * @return 分页结果
     */
    PageResult<ProductListResponse> pageAdmin(String status, int page, int size);

    /**
     * @brief 商品详情（浏览计数、底价脱敏）
     * @param id 商品 id
     * @return 详情
     */
    ProductDetailResponse detail(Long id);

    /**
     * @brief 发布商品（进入待审核）
     * @param request 发布请求
     * @return 商品 id
     */
    Long create(ProductCreateRequest request);

    /**
     * @brief 编辑商品
     * @param id 商品 id
     * @param request 编辑请求
     */
    void update(Long id, ProductUpdateRequest request);

    /**
     * @brief 上架/下架
     * @param id 商品 id
     * @param status ON_SALE 或 OFF_SHELF
     */
    void changeStatus(Long id, String status);

    /**
     * @brief 删除商品（逻辑删除）
     * @param id 商品 id
     */
    void delete(Long id);

    /**
     * @brief 审核商品
     * @param id 商品 id
     * @param request 审核请求
     */
    void audit(Long id, ProductAuditRequest request);

    /**
     * @brief 强制下架（管理员）
     * @param id 商品 id
     */
    void forceOffline(Long id);

    /**
     * @brief 分类列表
     * @return 分类列表
     */
    List<CategoryResponse> listCategories();

    /**
     * @brief 锁定商品（内部接口，供 order 调用）
     * @param id 商品 id
     * @return 锁定成功返回 true
     */
    boolean lock(Long id);

    /**
     * @brief 解锁商品（订单取消回滚）
     * @param id 商品 id
     * @return 解锁成功返回 true
     */
    boolean unlock(Long id);

    /**
     * @brief 标记售出（支付成功）
     * @param id 商品 id
     * @return 成功返回 true
     */
    boolean markSold(Long id);
}
