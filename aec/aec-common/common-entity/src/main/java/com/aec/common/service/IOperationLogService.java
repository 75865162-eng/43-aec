package com.aec.common.service;

import java.util.List;
import java.util.Map;

import com.baomidou.mybatisplus.extension.service.IService;
import com.aec.common.mvc.BizException;
import com.aec.common.pojo.entity.OperationLog;
import com.aec.common.user.UserInfo;

public interface IOperationLogService extends IService<OperationLog> {
		List<Map<String,Object>> getLoglist(String userid);
	    int recordLogin(UserInfo user,String ip,String isautoLogin)throws BizException;
	    Map<String,Object> getLogCount(String userid);
		List<OperationLog> getOperateRecoedLast5(String userid,String description);
}
