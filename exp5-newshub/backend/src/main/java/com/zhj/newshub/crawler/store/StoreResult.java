package com.zhj.newshub.crawler.store;

/**
 * 入库结果。affectedRows 语义来自 MySQL：
 * 1 新增，2 更新，0 内容完全没变化。
 */
public record StoreResult(Long newsId, int affectedRows) {

    public boolean inserted() {
        return affectedRows == 1;
    }

    public boolean updated() {
        return affectedRows == 2;
    }
}
