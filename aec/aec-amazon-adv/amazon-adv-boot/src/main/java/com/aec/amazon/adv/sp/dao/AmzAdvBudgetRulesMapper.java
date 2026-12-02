package com.aec.amazon.adv.sp.dao;

import java.util.Map;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.aec.amazon.adv.controller.pojo.dto.QueryForList;
import com.aec.amazon.adv.sp.pojo.AmzAdvBudgetRules;
import com.aec.amazon.base.BaseMapper;

@Mapper
public interface AmzAdvBudgetRulesMapper extends BaseMapper<AmzAdvBudgetRules>{

	PageList<Map<String,Object>> list(@Param("param")QueryForList param, PageBounds pageBounds);

}
