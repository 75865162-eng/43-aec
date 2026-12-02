package com.aec.amazon.orders.mapper;


 
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.aec.amazon.orders.pojo.entity.AmzOrderMain;

/**
 * <p>
 * 订单备注 Mapper 接口
 * </p>
 *
 * @author aec team
 * @since 2022-05-14
 */
@Mapper
public interface AmzOrderMainMapper extends BaseMapper<AmzOrderMain> {

	void removeDataArchive(@Param("amazonAuthId") String amazonAuthId);
}
