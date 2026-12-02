package com.aec.amazon.auth.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.aec.amazon.auth.pojo.entity.AmazonGroupInfo;

public interface IAmazonGroupInfoService extends IService<AmazonGroupInfo> {

	AmazonGroupInfo getByGroupid(String groupid);

	boolean saveOrUpdateByGroupid(AmazonGroupInfo groupInfo);
}
