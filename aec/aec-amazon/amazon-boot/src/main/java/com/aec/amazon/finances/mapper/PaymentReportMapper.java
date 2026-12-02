package com.aec.amazon.finances.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.aec.amazon.finances.pojo.entity.PaymentReport;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface PaymentReportMapper extends BaseMapper<PaymentReport> {

    int insertBatch(@Param("list") List<PaymentReport> list);

}




