package com.aec.manager.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.aec.manager.pojo.dto.CustomerOrderListDTO;
import com.aec.manager.pojo.dto.CustomerOrderQueryDTO;
import com.aec.manager.pojo.entity.SysCustomerOrder;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * <p>
 *   Mapper 接口
 * </p>
 *
 * @author aec team
 * @since 2022-09-27
 */
@Mapper
public interface SysCustomerOrderMapper extends BaseMapper<SysCustomerOrder> {

    IPage<CustomerOrderListDTO> selectOrderList(IPage<CustomerOrderListDTO> page, @Param("query") CustomerOrderQueryDTO query);

    IPage<CustomerOrderListDTO> selectOrderAllList(IPage<CustomerOrderListDTO> page,@Param("query")  CustomerOrderQueryDTO query);
}