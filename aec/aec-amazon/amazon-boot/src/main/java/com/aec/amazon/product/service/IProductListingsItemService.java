package com.aec.amazon.product.service;


import java.util.List;

import com.amazon.spapi.client.ApiException;
import com.amazon.spapi.model.listings.Item;
import com.amazon.spapi.model.listings.ListingsItemSubmissionResponse;
import com.aec.amazon.auth.pojo.entity.AmazonAuthority;
import com.aec.amazon.auth.service.IRunAmazonService;
import com.aec.amazon.product.pojo.dto.ProductAsyncInitDTO;
import com.aec.amazon.product.pojo.dto.ProductListingItemDTO;
import com.aec.amazon.product.pojo.dto.ProductListingPushDTO;
import com.aec.amazon.product.pojo.entity.AmzProductRefreshType;
import com.aec.amazon.product.pojo.entity.ProductInfo;
import okhttp3.Call;

public interface IProductListingsItemService extends IRunAmazonService{

	Item captureListMatchingProduct(AmazonAuthority amazonAuthority, String sku, List<String> marketplaces,String issueLocale, List<String> includedData );

	Call captureListMatchingProductSync(AmazonAuthority amazonAuthority, AmzProductRefreshType amzProductRefresh, List<String> marketList);

	public void handlerResult(Item result, AmazonAuthority amazonAuthority,AmzProductRefreshType mrefresh) ;

	void handlerFailure(AmazonAuthority amazonAuthority, AmzProductRefreshType amzProductRefresh, ApiException e);
	
	void stopTask();

	void runTask();

	ProductInfo pushAsin(ProductListingItemDTO dto);
	ListingsItemSubmissionResponse putListingsItem(ProductListingPushDTO dto);
	Object deleteAsin(ProductListingItemDTO dto);

	ProductInfo saveAsin(ProductListingItemDTO dto);
	
	public ListingsItemSubmissionResponse changePriceSku(ProductListingItemDTO dto);

    Object patchListingsItem(ProductListingPushDTO dto);

    Integer syncProductInfo(ProductAsyncInitDTO dto);
}
