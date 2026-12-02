package com.aec.amazon.report.service.impl;

import java.util.Date;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.aec.amazon.report.mapper.ReportRequestRecordMapper;
import com.aec.amazon.report.pojo.entity.ReportRequestRecord;
import com.aec.amazon.report.service.IReportRequestRecordService;

import lombok.RequiredArgsConstructor;

 
/**
 * 用户业务类
 */
@Service
@RequiredArgsConstructor
public class ReportRequestRecordServiceImpl extends ServiceImpl<ReportRequestRecordMapper, ReportRequestRecord> implements IReportRequestRecordService {@Override
	
	public Date lastUpdateRequestByType(Map<String, Object> param) {
		// TODO Auto-generated method stub
		return this.baseMapper.lastUpdateRequestByType(param);
	}
	
}
