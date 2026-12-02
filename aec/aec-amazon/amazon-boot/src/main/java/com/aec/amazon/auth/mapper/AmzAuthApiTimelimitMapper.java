package com.aec.amazon.auth.mapper;

import com.aec.amazon.auth.pojo.entity.AmzAuthApiTimelimit;

import org.apache.ibatis.annotations.Mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;

/**
 * <p>
 * 新版本SPI-API使用 Mapper 接口
 * </p>
 *
 * @author aec team
 * @since 2022-06-24
 */
@Mapper
public interface AmzAuthApiTimelimitMapper extends BaseMapper<AmzAuthApiTimelimit> {

}
