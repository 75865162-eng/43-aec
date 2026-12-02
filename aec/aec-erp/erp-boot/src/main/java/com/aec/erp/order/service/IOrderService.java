package com.aec.erp.order.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.aecob.common.pojo.entity.BasePageQuery;
import com.aecob.common.user.UserInfo;
import com.aec.erp.common.pojo.entity.ChartLine;
import com.aec.erp.order.pojo.entity.Order;
import org.apache.poi.ss.usermodel.Sheet;

import java.util.List;
import java.util.Map;

public interface IOrderService extends IService<Order> {
    IPage<Map<String,Object>> findByCondition(BasePageQuery dto);
    public IPage<Map<String, Object>> findOrderByCondition(BasePageQuery dto);
    public List<Map<String, Object>> listOrderByCondition(BasePageQuery dto);
    IPage<Map<String, Object>> findMaterialByCondition(Page<?> page, Map<String, String> map);
    List<Map<String, Object>> findMaterialBySelect(Map<String, String> map);
    String uploadOrder(Sheet sheet, UserInfo user,String warehouseid);
    public String getCountryCode(String countryName);
    public void summary();

    ChartLine findOrderSummaryBySku(String companyid, String warehouseid, String sku, String daysize, UserInfo userinfo);
}
