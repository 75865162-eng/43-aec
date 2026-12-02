package com.aec.admin.service.impl;

import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.aec.admin.mapper.SysCompanyMapper;
import com.aec.admin.pojo.entity.SysCompany;
import com.aec.admin.service.ISysCompanyService;

@Service
public class SysCompanyServiceImpl extends ServiceImpl<SysCompanyMapper, SysCompany> implements ISysCompanyService {

}
