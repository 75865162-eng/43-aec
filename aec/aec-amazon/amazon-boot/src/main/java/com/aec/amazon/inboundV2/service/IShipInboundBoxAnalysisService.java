package com.aec.amazon.inboundV2.service;

import com.aec.amazon.inboundV2.pojo.dto.BoxAnalysisDTO;
import com.aec.amazon.inboundV2.pojo.dto.BoxInfo;
import com.aecob.common.user.UserInfo;

import java.util.List;
import java.util.Map;

public interface IShipInboundBoxAnalysisService {

    List<BoxInfo> boxAnalysis(UserInfo user, BoxAnalysisDTO dto);

}
