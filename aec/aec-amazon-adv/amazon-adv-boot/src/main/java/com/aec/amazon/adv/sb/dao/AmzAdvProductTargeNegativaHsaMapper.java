package com.aec.amazon.adv.sb.dao;

import java.util.List;
import java.util.Map;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.aec.amazon.adv.sb.pojo.AmzAdvProductTargeNegativaHsa;
import com.aec.amazon.base.BaseMapper;

import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface AmzAdvProductTargeNegativaHsaMapper  extends BaseMapper<AmzAdvProductTargeNegativaHsa>{
	
	int insertBatch(List<AmzAdvProductTargeNegativaHsa> list);
	
	PageList<Map<String,Object>> getProductNegativaTargeList(Map<String,Object> map, PageBounds pageBounds);

}