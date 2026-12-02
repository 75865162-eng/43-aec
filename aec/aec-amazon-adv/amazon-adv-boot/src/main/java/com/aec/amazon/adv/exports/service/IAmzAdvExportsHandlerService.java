package com.aec.amazon.adv.exports.service;

import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.alibaba.fastjson.JSONReader;
import com.aec.amazon.adv.report.pojo.AmzAdvSnapshot;

public interface IAmzAdvExportsHandlerService {
    int treatJSON(AmzAdvSnapshot record, JSONReader jsonReader);
}
