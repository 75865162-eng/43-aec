package com.aec.manager.service.impl;

import com.aec.manager.pojo.entity.Shop;
import com.aec.manager.mapper.ShopMapper;
import com.aec.manager.service.IShopService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;

import org.springframework.stereotype.Service;

/**
 * <p>
 * 店铺表 服务实现类
 * </p>
 *
 * @author aec team
 * @since 2022-09-27
 */
@Service
public class ShopServiceImpl extends ServiceImpl<ShopMapper, Shop> implements IShopService {

}