package com.aec.erp.thirdparty.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.aec.erp.thirdparty.pojo.dto.ThirdpartyWarehouseInvDTO;
import com.aec.erp.thirdparty.pojo.entity.ThirdPartyWarehouseInventoryK5;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;
import java.util.Map;

@Mapper
public interface ThirdPartyWarehouseInventoryMapperK5 extends BaseMapper<ThirdPartyWarehouseInventoryK5> {
    List<Map<String, Object>> findByDto(ThirdpartyWarehouseInvDTO dto);
}
