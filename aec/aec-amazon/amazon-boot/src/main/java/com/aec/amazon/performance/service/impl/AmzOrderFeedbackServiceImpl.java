package com.aec.amazon.performance.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.aec.amazon.auth.pojo.entity.Marketplace;
import com.aec.amazon.inventory.pojo.vo.ProductInventoryVo;
import com.aec.amazon.performance.mapper.AmzOrderFeedbackMapper;
import com.aec.amazon.performance.pojo.dto.PerformanceReportListDTO;
import com.aec.amazon.performance.pojo.entity.AmzCouponAsin;
import com.aec.amazon.performance.pojo.entity.AmzOrderFeedback;
import com.aec.amazon.performance.service.IAmzOrderFeedbackService;
import com.aec.amazon.product.pojo.entity.ProductInfo;
import com.aecob.common.pojo.entity.Picture;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author aec team
 * @since 2022-06-17
 */
@Service
@RequiredArgsConstructor
public class AmzOrderFeedbackServiceImpl extends ServiceImpl<AmzOrderFeedbackMapper, AmzOrderFeedback> implements IAmzOrderFeedbackService {
    public IPage<Map<String, Object>> findByCondition(PerformanceReportListDTO dto) {
        IPage<Map<String, Object>> page = this.baseMapper.findByCondition(dto.getPage(), dto);
        return page;
    }
}

