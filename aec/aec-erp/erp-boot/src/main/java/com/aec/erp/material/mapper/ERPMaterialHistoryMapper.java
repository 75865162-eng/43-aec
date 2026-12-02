package com.aec.erp.material.mapper;

import java.util.List;
import java.util.Map;

import org.apache.ibatis.annotations.Mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.aec.erp.material.pojo.entity.ERPMaterialHistory;
@Mapper
public interface ERPMaterialHistoryMapper extends BaseMapper<ERPMaterialHistory>{

	List<Map<String,Object>> selectProPriceHisById(String id);
    
}