package com.aec.admin.service.impl;

import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.aec.admin.mapper.SysUserWechatMPMapper;
import com.aec.admin.pojo.entity.SysUserWechatMP;
import com.aec.admin.service.ISysUserWechatMPService;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class SysUserWechatMPServiceImpl extends ServiceImpl<SysUserWechatMPMapper, SysUserWechatMP> implements ISysUserWechatMPService {

}
