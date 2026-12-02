package com.aec.amazon.profit.mapper;


import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.aec.amazon.profit.pojo.entity.InplaceFeeFormat;
@Mapper
public interface InplaceFeeFormatMapper  extends BaseMapper<InplaceFeeFormat> {
	
	InplaceFeeFormat findByInvplaceFeeId(@Param("invplaceFee")String invplaceFee, @Param("isStandard")boolean isStandard, @Param("country")String country,@Param("producttierId") String producttierId);
	
	InplaceFeeFormat findByProductTierId(String productTierId);

}
