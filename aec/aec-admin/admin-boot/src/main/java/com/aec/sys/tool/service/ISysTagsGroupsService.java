package com.aec.sys.tool.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.aec.sys.tool.pojo.entity.SysTagsGroups;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author aec team
 * @since 2022-10-28
 */
public interface ISysTagsGroupsService extends IService<SysTagsGroups> {

	void disableList(String groupid);

}
