package com.aec.amazon.profit.service;
import com.baomidou.mybatisplus.extension.service.IService;
import com.aec.amazon.profit.pojo.entity.InplaceFeeFormat;

public interface IInplaceFeeFormatService extends IService<InplaceFeeFormat>{

	InplaceFeeFormat findByInvplaceFeeId(String invplaceFee, boolean isStandard, String country,String producttierId);

	InplaceFeeFormat findByProductTierId(String productTierId);

}
