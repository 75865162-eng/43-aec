package com.aec.amazon.profit.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.aec.amazon.profit.pojo.entity.InplaceFee;
@Mapper
public interface InplaceFeeMapper extends BaseMapper<InplaceFee>{

	List<InplaceFee> findAll();

	List<InplaceFee> findByCountry(String country);
}