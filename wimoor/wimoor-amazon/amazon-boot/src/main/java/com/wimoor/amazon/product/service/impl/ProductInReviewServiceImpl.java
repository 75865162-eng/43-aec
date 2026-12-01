package com.wimoor.amazon.product.service.impl;

import com.amazon.spapi.SellingPartnerAPIAA.LWAException;
import com.amazon.spapi.api.CustomerFeedbackApi;
import com.amazon.spapi.client.ApiException;
import com.amazon.spapi.model.customerfeedback.*;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.wimoor.amazon.auth.pojo.entity.AmazonAuthority;
import com.wimoor.amazon.auth.service.IAmazonAuthorityService;
import com.wimoor.amazon.auth.service.impl.ApiBuildService;
import com.wimoor.amazon.product.pojo.entity.AmzProductRefreshType;
import com.wimoor.amazon.product.pojo.entity.ProductInReview;
import com.wimoor.amazon.product.service.IProductInReviewService;
import com.wimoor.amazon.product.mapper.ProductInReviewMapper;
import com.wimoor.amazon.product.service.IProductInfoService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
* @author liufei
* @description 针对表【t_product_in_review】的数据库操作Service实现
* @createDate 2025-07-09 17:29:52
*/
@Service
public class ProductInReviewServiceImpl extends ServiceImpl<ProductInReviewMapper, ProductInReview>
    implements IProductInReviewService {

    /**
     * Customer Feedback API (2024-06-01) 服务端仅接受 7 个 marketplaceId 枚举，
     * 不含加拿大/墨西哥/巴西。北美为联合商城(US/CA/MX/BR)，评论洞察统一从 US 站点可取，
     * 故将 CA/MX/BR(及 NULL/未知值) 归一到 US 入口 ATVPDKIKX0DER 再发起请求，
     * 避免原样透传 CA(A2EUQ1WTGCTBG2) 触发 400 InvalidInput enum constraint。
     * 商品自身的站点归属不受影响，仅映射“评论接口请求参数”。
     */
    private static final String CF_US_MARKETPLACE = "ATVPDKIKX0DER";
    private static final Set<String> CF_SUPPORTED_MARKETPLACES = new HashSet<>(Arrays.asList(
        "ATVPDKIKX0DER", // US
        "A1F83G8C2ARO7P", // UK
        "A1PA6795UKMFR9", // DE
        "A1RKKUPIHCS9HS", // ES
        "A1VC38T7YXB528", // JP
        "A13V1IB3VIYZZH", // FR
        "APJ6JRA9NG5V4"  // IT
    ));

    /**
     * 把商品 marketplaceId 映射为 Customer Feedback API 可接受的值。
     * 7 个原生支持站点原样透传；其余（CA/MX/BR/NULL/未知）归一到 US 入口。
     */
    private String mapFeedbackMarketplaceId(String marketplaceid) {
        if (marketplaceid != null && CF_SUPPORTED_MARKETPLACES.contains(marketplaceid)) {
            return marketplaceid;
        }
        return CF_US_MARKETPLACE;
    }

    @Autowired
    @Lazy
    IAmazonAuthorityService amazonAuthorityService;

    @Autowired
    @Lazy
    IProductInfoService iProductInfoService;

    @Autowired
    ApiBuildService apiBuildService;
    @Override
    public void capture(AmazonAuthority amazonAuthority, AmzProductRefreshType skuRefresh) {
        CustomerFeedbackApi api = apiBuildService.getCustomerFeedbackApi(amazonAuthority);
        try {
            // 需要通过pid获取产品信息来获取asin和marketplaceid
            // 这里暂时使用空值，实际使用时需要从产品信息表获取
            ItemReviewTopicsResponse response = api.getItemReviewTopics(skuRefresh.getAsin(), mapFeedbackMarketplaceId(skuRefresh.getMarketplaceid()), "STAR_RATING_IMPACT");
            System.out.println(response.toString());

        } catch (ApiException e) {
            throw new RuntimeException(e);
        } catch (LWAException e) {
            throw new RuntimeException(e);
        }
    }

    @Override
    public ItemReviewTopicsResponse getItemReviewTopics(String  amazonauthid, String asin, String marketplaceid,String sortBy) {
        AmazonAuthority amazonAuthority = this.amazonAuthorityService.getById(amazonauthid);
        CustomerFeedbackApi api = apiBuildService.getCustomerFeedbackApi(amazonAuthority);
        try {
            ItemReviewTopicsResponse response = api.getItemReviewTopics(asin, mapFeedbackMarketplaceId(marketplaceid), sortBy);
            return response;

        } catch (ApiException e) {
            throw new RuntimeException(e);
        } catch (LWAException e) {
            throw new RuntimeException(e);
        }
    }

    @Override
    public ItemReviewTrendsResponse getItemReviewTrends(String  amazonauthid, String asin, String marketplaceid) {
        AmazonAuthority amazonAuthority = this.amazonAuthorityService.getById(amazonauthid);
        CustomerFeedbackApi api = apiBuildService.getCustomerFeedbackApi(amazonAuthority);
        try {
            ItemReviewTrendsResponse response = api.getItemReviewTrends(asin, mapFeedbackMarketplaceId(marketplaceid));
            return response;

        } catch (ApiException e) {
            throw new RuntimeException(e);
        } catch (LWAException e) {
            throw new RuntimeException(e);
        }
    }

    @Override
    public BrowseNodeResponse getItemBrowseNode(String amazonauthid, String asin, String marketplaceid) {
        AmazonAuthority amazonAuthority = this.amazonAuthorityService.getById(amazonauthid);
        CustomerFeedbackApi api = apiBuildService.getCustomerFeedbackApi(amazonAuthority);
        try {
            BrowseNodeResponse response = api.getItemBrowseNode(asin, mapFeedbackMarketplaceId(marketplaceid));
            return response;
        } catch (ApiException e) {
            throw new RuntimeException(e);
        } catch (LWAException e) {
            throw new RuntimeException(e);
        }
    }

    @Override
    public BrowseNodeReviewTopicsResponse getBrowseNodeReviewTopics(String amazonauthid, String marketplaceid, String browsenode, String sortby) {
        AmazonAuthority amazonAuthority = this.amazonAuthorityService.getById(amazonauthid);
        CustomerFeedbackApi api = apiBuildService.getCustomerFeedbackApi(amazonAuthority);
        try {
            BrowseNodeReviewTopicsResponse response = api.getBrowseNodeReviewTopics(browsenode, mapFeedbackMarketplaceId(marketplaceid), sortby);
            return response;
        } catch (ApiException e) {
            throw new RuntimeException(e);
        } catch (LWAException e) {
            throw new RuntimeException(e);
        }
    }

    @Override
    public BrowseNodeReviewTrendsResponse getBrowseNodeReviewTrends(String amazonauthid, String marketplaceid, String browsenode) {
        AmazonAuthority amazonAuthority = this.amazonAuthorityService.getById(amazonauthid);
        CustomerFeedbackApi api = apiBuildService.getCustomerFeedbackApi(amazonAuthority);
        try {
            BrowseNodeReviewTrendsResponse response = api.getBrowseNodeReviewTrends(browsenode, mapFeedbackMarketplaceId(marketplaceid));
            return response;
        } catch (ApiException e) {
            throw new RuntimeException(e);
        } catch (LWAException e) {
            throw new RuntimeException(e);
        }

    }

    @Override
    public BrowseNodeReturnTopicsResponse getBrowseNodeReturnTopics(String amazonauthid, String marketplaceid, String browsenode) {
        AmazonAuthority amazonAuthority = this.amazonAuthorityService.getById(amazonauthid);
        CustomerFeedbackApi api = apiBuildService.getCustomerFeedbackApi(amazonAuthority);
        try {
            BrowseNodeReturnTopicsResponse response = api.getBrowseNodeReturnTopics(browsenode, mapFeedbackMarketplaceId(marketplaceid));
            return response;
        } catch (ApiException e) {
            throw new RuntimeException(e);
        } catch (LWAException e) {
            throw new RuntimeException(e);
        }
    }

    @Override
    public BrowseNodeReturnTrendsResponse getBrowseNodeReturnTrends(String amazonauthid, String marketplaceid, String browsenode) {
        AmazonAuthority amazonAuthority = this.amazonAuthorityService.getById(amazonauthid);
        CustomerFeedbackApi api = apiBuildService.getCustomerFeedbackApi(amazonAuthority);
        try {
            BrowseNodeReturnTrendsResponse response = api.getBrowseNodeReturnTrends(browsenode, mapFeedbackMarketplaceId(marketplaceid));
            return response;
        } catch (ApiException e) {
            throw new RuntimeException(e);
        } catch (LWAException e) {
            throw new RuntimeException(e);
        }
    }


}




