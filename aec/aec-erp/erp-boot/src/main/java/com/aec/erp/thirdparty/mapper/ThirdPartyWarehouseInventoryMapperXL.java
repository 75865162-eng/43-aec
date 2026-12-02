package com.aec.erp.thirdparty.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.aec.erp.thirdparty.pojo.dto.ThirdpartyWarehouseInvDTO;
import com.aec.erp.thirdparty.pojo.entity.ThirdPartyWarehouseInventoryOps;
import com.aec.erp.thirdparty.pojo.entity.ThirdPartyWarehouseInventoryXL;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;
import java.util.Map;

@Mapper
public interface ThirdPartyWarehouseInventoryMapperXL extends BaseMapper<ThirdPartyWarehouseInventoryXL> {
    List<Map<String, Object>> findByDto(ThirdpartyWarehouseInvDTO dto);
}
