package com.aec.amazon.profit.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.aec.amazon.profit.pojo.entity.ManualProcessingFee;

@Mapper
public interface ManualProcessingFeeMapper  extends BaseMapper<ManualProcessingFee> {
	List<ManualProcessingFee> findByCountry(String country);
}