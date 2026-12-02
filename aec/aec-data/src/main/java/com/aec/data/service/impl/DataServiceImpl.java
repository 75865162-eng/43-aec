package com.aec.data.service.impl;
import com.aec.data.config.DataSource;
import com.aec.data.config.DataSourceNames;
import com.aec.data.service.IDataService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

@Service
public class DataServiceImpl implements IDataService {
    @Autowired
    JdbcTemplate jdbcTemplate;

    @Override
    @DataSource(name = DataSourceNames.slave)
    public List<Map<String, Object>> queryLocal(String sql) {
        List<Map<String, Object>> maps = jdbcTemplate.queryForList(sql);
        return maps;
    }

    @Override
    @DataSource(name = DataSourceNames.master)
    public List<Map<String, Object>> queryRemote(String sql) {
        List<Map<String, Object>> maps = jdbcTemplate.queryForList(sql);
        return maps;
    }

    @Override
    @DataSource(name = DataSourceNames.slave)
    public void updateLocal(String sql) {
         jdbcTemplate.update(sql);
    }

    @Override
    @DataSource(name = DataSourceNames.master)
    public void updateRemote(String sql) {
        jdbcTemplate.update(sql);
    }


    @DataSource(name = DataSourceNames.slave)
    public void insertLog(String logs) {
        String sql = "INSERT INTO db_datamove.t_logs ( `logs`,`opttime`)  VALUES('"+logs+"',now())";
        jdbcTemplate.update(sql);
    }

}
