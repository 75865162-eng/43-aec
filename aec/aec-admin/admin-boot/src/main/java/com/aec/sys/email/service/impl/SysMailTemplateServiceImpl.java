package com.aec.sys.email.service.impl;

import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.aec.sys.email.mapper.SysMailTemplateMapper;
import com.aec.sys.email.pojo.entity.SysMailTemplate;
import com.aec.sys.email.service.ISysMailTemplateService;

import lombok.RequiredArgsConstructor;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author aec team
 * @since 2023-08-09
 */
@Service
@RequiredArgsConstructor
public class SysMailTemplateServiceImpl extends ServiceImpl<SysMailTemplateMapper, SysMailTemplate> implements ISysMailTemplateService {

	
}
