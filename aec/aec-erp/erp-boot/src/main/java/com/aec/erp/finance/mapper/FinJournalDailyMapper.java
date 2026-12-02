package com.aec.erp.finance.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.aec.erp.finance.pojo.entity.FinJournalDaily;
@Mapper
public interface FinJournalDailyMapper extends BaseMapper<FinJournalDaily> {
	FinJournalDaily selectByday(@Param("day")String day,@Param("acct")String acct);
	List<FinJournalDaily> selectAfterByday(@Param("day")String day,@Param("acct")String acct);
}