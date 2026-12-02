package com.aec.erp.ship.pojo.dto;

import java.util.List;

import com.aec.erp.material.pojo.vo.MaterialVO;

import lombok.Data;

@Data
public class QuotaInfoDTO {
 List<MaterialVO> list;
 String warehouseid;
 String formid;
 String type;
}
