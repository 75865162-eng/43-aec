package com.aec.admin.service;


import java.math.BigInteger;
import java.util.List;

import com.baomidou.mybatisplus.extension.service.IService;
import com.aec.admin.pojo.dto.RolePermissionDTO;
import com.aec.admin.pojo.entity.SysRolePermission;

public interface ISysRolePermissionService extends IService<SysRolePermission> {

    List<BigInteger> listPermissionId(BigInteger moduleId,BigInteger roleId);
    List<BigInteger> listPermissionId(BigInteger roleId);
    boolean update(RolePermissionDTO rolePermission);
	List<BigInteger> listMenuPermissionId(BigInteger menuId);


}
