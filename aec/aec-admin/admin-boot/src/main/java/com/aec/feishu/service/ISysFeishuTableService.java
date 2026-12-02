package com.aec.feishu.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.aec.feishu.pojo.entity.SysFeishuTable;

import java.util.List;

public interface ISysFeishuTableService extends IService<SysFeishuTable> {
    
    List<String> getTypeList(String appId);
    
}
