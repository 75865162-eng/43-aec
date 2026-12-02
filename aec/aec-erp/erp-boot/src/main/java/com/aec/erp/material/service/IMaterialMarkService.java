package com.aec.erp.material.service;


import com.baomidou.mybatisplus.extension.service.IService;
import com.aecob.common.user.UserInfo;
import com.aec.erp.material.pojo.entity.MaterialMark;

public interface IMaterialMarkService extends IService<MaterialMark>{
	  public boolean saveNotice(UserInfo user,String materialid,String notice) ; 
	  public boolean hide(UserInfo user,String materialid)  ;
	  public boolean show(UserInfo user,String materialid) ;
	  public MaterialMark showNotice(String materialid);
}
