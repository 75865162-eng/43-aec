package com.aec.erp.material.service.impl;


import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.aec.erp.material.mapper.DimensionsInfoMapper;
import com.aec.erp.material.pojo.entity.DimensionsInfo;
import com.aec.erp.material.service.IDimensionsInfoService;

import lombok.RequiredArgsConstructor;

@Service("dimensionsInfoService")
@RequiredArgsConstructor
public class DimensionsInfoServiceImpl extends ServiceImpl<DimensionsInfoMapper,DimensionsInfo> implements IDimensionsInfoService {

}
