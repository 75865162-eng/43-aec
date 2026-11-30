package com.wimoor.amazon.product.service;

import com.wimoor.amazon.auth.pojo.entity.AmazonAuthority;
import com.wimoor.common.result.Result;

import java.util.Map;

/**
 * 批量同步当前在售 listing。
 * 现有链路只按历史 sku 逐条刷新（大多已下架返回 404），无法发现并补齐当前在售商品。
 * 本服务直接调用 Listings 批量接口拉取全部在售 listing，一次落库 sku/asin/标题/图片/售价/库存。
 */
public interface IProductBatchSyncService {

    /**
     * 全量同步指定授权、指定站点的当前在售 listing。
     *
     * @param auth          授权
     * @param marketplaceId 站点 ID
     * @param maxPages      最多翻页数（0 表示不限，用于单次手动触发保护）
     * @return 统计信息：total/created/updated/withImage/withPrice/failed
     */
    Map<String, Object> syncListings(AmazonAuthority auth, String marketplaceId, int maxPages);

    /**
     * 按 authId + 站点同步（供 controller 手动触发）。
     */
    Result<?> syncByAuth(String authid, String marketplaceId, int maxPages);
}
