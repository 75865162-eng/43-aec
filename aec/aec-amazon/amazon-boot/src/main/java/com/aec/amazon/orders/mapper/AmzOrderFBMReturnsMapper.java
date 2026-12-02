package com.aec.amazon.orders.mapper;

import java.util.List;
import java.util.Map;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.aec.amazon.common.pojo.dto.SummaryMutilParameterQueryDTO;
import com.aec.amazon.orders.pojo.dto.AmazonOrdersReturnDTO;
import com.aec.amazon.orders.pojo.entity.AmzOrderFBMReturns;
import com.aec.amazon.orders.pojo.vo.AmazonOrdersReturnVo;

@Mapper
public interface AmzOrderFBMReturnsMapper extends BaseMapper<AmzOrderFBMReturns> {
	List<Map<String,Object>> returnsOrder(SummaryMutilParameterQueryDTO parameter);
	Map<String,Object> findByOrderIdSku(SummaryMutilParameterQueryDTO parameter);
	Map<String,Object> returnsOrderSum(SummaryMutilParameterQueryDTO parameter);
	IPage<AmazonOrdersReturnVo> selectReturnsList(Page<?> page,@Param("param")AmazonOrdersReturnDTO param);
	List<AmazonOrdersReturnVo> selectReturnsList(@Param("param")AmazonOrdersReturnDTO param);
}
 
