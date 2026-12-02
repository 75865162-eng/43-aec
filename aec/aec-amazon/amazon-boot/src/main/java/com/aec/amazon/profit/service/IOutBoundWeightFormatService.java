package com.aec.amazon.profit.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.aec.amazon.profit.pojo.entity.OutboundWeightFormat;

public interface IOutBoundWeightFormatService extends IService<OutboundWeightFormat> {

	OutboundWeightFormat findByProductTierId(String productTierId);


}
