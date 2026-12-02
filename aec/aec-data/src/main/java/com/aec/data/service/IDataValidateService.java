package com.aec.data.service;

import com.aec.data.pojo.entity.DataQuery;

public interface IDataValidateService {
    DataQuery validateField(String database, String tableName);
}
