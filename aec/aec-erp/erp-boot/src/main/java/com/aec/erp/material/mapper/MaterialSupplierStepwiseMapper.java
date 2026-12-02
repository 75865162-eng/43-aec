package com.aec.erp.material.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.aec.erp.material.pojo.entity.MaterialSupplierStepwise;
@Mapper
public interface MaterialSupplierStepwiseMapper extends BaseMapper<MaterialSupplierStepwise>{

	List<MaterialSupplierStepwise> selectSupplierByMainId(@Param("id")String id, @Param("supid")String supid);
    
}