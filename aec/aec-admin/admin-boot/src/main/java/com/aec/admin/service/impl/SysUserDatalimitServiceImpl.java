package com.aec.admin.service.impl;

import com.aec.admin.pojo.entity.SysUserDatalimit;
import com.aec.admin.mapper.SysUserDatalimitMapper;
import com.aec.admin.service.ISysUserDatalimitService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.stereotype.Service;

/**
 * <p>
 * 用户数据权限，放在用户信息中，登录后将在所有模块生效 服务实现类
 * </p>
 *
 * @author aec team
 * @since 2022-09-29
 */
@Service
public class SysUserDatalimitServiceImpl extends ServiceImpl<SysUserDatalimitMapper, SysUserDatalimit> implements ISysUserDatalimitService {

}
