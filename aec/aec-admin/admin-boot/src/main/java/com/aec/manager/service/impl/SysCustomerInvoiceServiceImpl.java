package com.aec.manager.service.impl;

import com.aec.manager.pojo.entity.SysCustomerInvoice;
import com.aec.manager.mapper.SysCustomerInvoiceMapper;
import com.aec.manager.service.ISysCustomerInvoiceService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;

import org.springframework.stereotype.Service;

import java.math.BigInteger;

/**
 * <p>
 * 客户发票表 服务实现类
 * </p>
 *
 * @author aec team
 * @since 2022-09-27
 */
@Service
public class SysCustomerInvoiceServiceImpl extends ServiceImpl<SysCustomerInvoiceMapper, SysCustomerInvoice> implements ISysCustomerInvoiceService {

    @Override
    public SysCustomerInvoice findByOrderId(BigInteger orderid) {
        return baseMapper.selectByOrderId(orderid);
    }
}