package com.aec.amazon.auth.service;

import java.util.List;
import java.util.Map;

import com.baomidou.mybatisplus.extension.service.IService;
import com.aec.amazon.auth.pojo.entity.AmazonGroup;
import com.aecob.common.user.UserInfo;

public interface IAmazonGroupService  extends IService<AmazonGroup> {
	List<AmazonGroup> getGroupByUser(UserInfo user);

	List<AmazonGroup> selectByShopId(String shopid);

	AmazonGroup findAmazonGroupByName(String groupname, String companyid);

	List<Map<String,Object>> selectTaskInfoList(String sellerid, String marketplaceid, String reportType);
}
