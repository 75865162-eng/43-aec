package com.aec.admin.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.aec.admin.pojo.entity.SysOauthClient;

public interface ISysOauthClientService extends IService<SysOauthClient> {
    void cleanCache();
}
