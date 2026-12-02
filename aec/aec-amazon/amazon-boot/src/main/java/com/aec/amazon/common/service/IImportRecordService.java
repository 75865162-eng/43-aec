package com.aec.amazon.common.service;

import java.util.List;

import com.baomidou.mybatisplus.extension.service.IService;
import com.aec.amazon.common.pojo.entity.ImportRecord;

 

public interface IImportRecordService extends IService<ImportRecord>{

	List<ImportRecord> getImportRecord(String shopid, String importtype);

}
