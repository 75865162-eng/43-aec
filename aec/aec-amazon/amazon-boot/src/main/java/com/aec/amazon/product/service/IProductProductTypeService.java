package com.aec.amazon.product.service;

import com.amazon.spapi.model.definitions.ProductTypeDefinition;
import com.amazon.spapi.model.definitions.ProductTypeList;
import com.aec.amazon.auth.pojo.entity.AmazonAuthority;
import com.aec.amazon.auth.service.IRunAmazonService;
import com.aec.amazon.product.pojo.dto.DefinitionsProductTypesDTO;

public interface IProductProductTypeService extends IRunAmazonService{
	public void captureProductType(AmazonAuthority amazonAuthority,String  marketplaceid) ;
	public ProductTypeList searchDefinitionsProductTypes(AmazonAuthority amazonAuthority, DefinitionsProductTypesDTO dto);
	ProductTypeDefinition captureTypeDefinition(AmazonAuthority amazonAuthority, DefinitionsProductTypesDTO dto);
}
