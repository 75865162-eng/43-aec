package com.aec.amazon.product.service;

import com.aec.amazon.product.pojo.entity.AmzProductPriceRecord;

import java.util.List;

import com.baomidou.mybatisplus.extension.service.IService;

/**
 * <p>
 * 用于记录调价 服务类
 * </p>
 *
 * @author aec team
 * @since 2023-06-28
 */
public interface IAmzProductPriceRecordService extends IService<AmzProductPriceRecord> {

	List<AmzProductPriceRecord> findPriceListByPid(String pid);
}
