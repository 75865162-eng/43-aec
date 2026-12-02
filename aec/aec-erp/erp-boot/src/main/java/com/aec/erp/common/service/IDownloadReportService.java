package com.aec.erp.common.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.aecob.common.user.UserInfo;
import com.aec.erp.common.pojo.entity.DownloadReport;

public interface IDownloadReportService  extends IService<DownloadReport> {
    void addRun(UserInfo user);
    void updateError(Throwable e, UserInfo user);
    void updateContent(byte[] byteArray, UserInfo user);
}
