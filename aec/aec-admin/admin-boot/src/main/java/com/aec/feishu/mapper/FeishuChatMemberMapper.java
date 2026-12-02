package com.aec.feishu.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.aec.feishu.pojo.entity.FeishuChatMember;
import org.apache.ibatis.annotations.Mapper;

/**
 * 飞书群成员Mapper
 */
@Mapper
public interface FeishuChatMemberMapper extends BaseMapper<FeishuChatMember> {
}
