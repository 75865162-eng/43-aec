package com.aec.amazon.profit.service.impl;

import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.aec.amazon.profit.mapper.IndividualFeeMapper;
import com.aec.amazon.profit.pojo.entity.IndividualFee;
import com.aec.amazon.profit.service.IIndividualFeeService;

import lombok.RequiredArgsConstructor;
@Service("individualFeeService")
@RequiredArgsConstructor
public class IndividualFeeServiceImpl  extends ServiceImpl<IndividualFeeMapper, IndividualFee> implements IIndividualFeeService {

}
