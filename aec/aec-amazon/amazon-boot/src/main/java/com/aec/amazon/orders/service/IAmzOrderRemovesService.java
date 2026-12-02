package com.aec.amazon.orders.service;

import org.apache.poi.xssf.streaming.SXSSFWorkbook;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.service.IService;
import com.aec.amazon.orders.pojo.dto.AmazonOrdersRemoveDTO;
import com.aec.amazon.orders.pojo.entity.AmzOrderRemoves;
import com.aec.amazon.orders.pojo.vo.AmazonOrdersRemoveVo;

public interface IAmzOrderRemovesService extends IService<AmzOrderRemoves>{
	
	IPage<AmazonOrdersRemoveVo> selectRemovesList(AmazonOrdersRemoveDTO condition);

	public void downloadRemoveslist(SXSSFWorkbook workbook,AmazonOrdersRemoveDTO condition);
}
