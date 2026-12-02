package com.aec.amazon.profit.mapper;

import org.apache.ibatis.annotations.Mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.aec.amazon.profit.pojo.entity.IndividualFee;
@Mapper
public interface IndividualFeeMapper extends BaseMapper<IndividualFee> {
	IndividualFee getByCountry(String country);
}