package com.wimoor.amazon.product.service.impl;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.amazon.spapi.model.listings.Item;
import com.amazon.spapi.model.listings.ItemSummaryByMarketplace;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.wimoor.amazon.auth.pojo.entity.AmazonAuthority;
import com.wimoor.amazon.auth.service.IAmazonAuthorityService;
import com.wimoor.amazon.product.pojo.entity.ProductInfo;
import com.wimoor.amazon.product.service.IProductInfoService;
import com.wimoor.amazon.product.service.IProductListingsItemService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;

/**
 * 自动补图框架：扫描缺失主图(image=NULL)且有 ASIN 的在售商品，
 * 按 SKU 调 Listings API 取主图，复用 handlerResult 完成图片下载落地(本地磁盘)与 image 回填。
 * 纯新增类，仅调用线上 jar 中已存在的方法，单条容错、限速防限流。
 */
@Service
public class ProductImageFillService {
    private static final Logger log = LoggerFactory.getLogger(ProductImageFillService.class);

    @Resource
    private IProductInfoService iProductInfoService;
    @Resource
    private IAmazonAuthorityService amazonAuthorityService;
    @Resource
    private IProductListingsItemService iProductListingsItemService;

    public Map<String, Object> fillMissingImages(String marketplaceid, int limit) {
        Map<String, Object> stat = new HashMap<String, Object>();
        if (limit <= 0) { limit = 200; }
        if (limit > 500) { limit = 500; }

        LambdaQueryWrapper<ProductInfo> base = new LambdaQueryWrapper<ProductInfo>()
                .isNull(ProductInfo::getImage)
                .isNotNull(ProductInfo::getAsin).ne(ProductInfo::getAsin, "")
                .eq(ProductInfo::getInvalid, false);
        if (marketplaceid != null && !marketplaceid.trim().isEmpty()) {
            base.eq(ProductInfo::getMarketplaceid, marketplaceid);
        }

        long before = iProductInfoService.count(base);

        LambdaQueryWrapper<ProductInfo> q = new LambdaQueryWrapper<ProductInfo>()
                .isNull(ProductInfo::getImage)
                .isNotNull(ProductInfo::getAsin).ne(ProductInfo::getAsin, "")
                .eq(ProductInfo::getInvalid, false);
        if (marketplaceid != null && !marketplaceid.trim().isEmpty()) {
            q.eq(ProductInfo::getMarketplaceid, marketplaceid);
        }
        q.last("LIMIT " + limit);

        List<ProductInfo> list = iProductInfoService.list(q);
        int scanned = list == null ? 0 : list.size();
        int skipped = 0, failed = 0;

        for (ProductInfo info : list) {
            try {
                AmazonAuthority auth = null;
                if (info.getAmazonAuthId() != null) {
                    auth = amazonAuthorityService.getById(info.getAmazonAuthId().toString());
                }
                if (auth == null) { skipped++; continue; }

                String mkt = info.getMarketplaceid() != null ? info.getMarketplaceid() : marketplaceid;
                List<String> markets = new ArrayList<String>();
                markets.add(mkt);
                List<String> included = new ArrayList<String>();
                included.add("summaries");
                included.add("attributes");

                Item item = iProductListingsItemService.captureListMatchingProduct(
                        auth, info.getSku(), markets, null, included);

                boolean hasMain = false;
                if (item != null && item.getSummaries() != null) {
                    for (ItemSummaryByMarketplace s : item.getSummaries()) {
                        if (s.getMainImage() != null && s.getMainImage().getLink() != null) {
                            hasMain = true;
                            break;
                        }
                    }
                }
                if (!hasMain) { skipped++; continue; }

                // 复用已验证的 handlerResult：内部完成主图下载落地(本地磁盘)并回填 image
                iProductListingsItemService.handlerResult(item, auth, null);
                log.info("[image-fill] filled sku={}, mkt={}, asin={}", info.getSku(), mkt, info.getAsin());
            } catch (Exception e) {
                failed++;
                log.warn("[image-fill] failed sku={}, err={}", info.getSku(), e.getMessage());
            }
            // Listings API 限流，每条间隔 500ms 留安全余量
            try { Thread.sleep(500); } catch (InterruptedException ie) { Thread.currentThread().interrupt(); break; }
        }

        long after = iProductInfoService.count(base);
        long filled = before - after;
        stat.put("scanned", scanned);
        stat.put("filled", filled > 0 ? filled : 0);
        stat.put("skipped", skipped);
        stat.put("failed", failed);
        stat.put("nullBefore", before);
        stat.put("nullAfter", after);
        log.info("[image-fill] done: scanned={}, filled={}, skipped={}, failed={}, null {}->{}",
                scanned, filled, skipped, failed, before, after);
        return stat;
    }
}
