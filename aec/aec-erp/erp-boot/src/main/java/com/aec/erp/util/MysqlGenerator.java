package com.aec.erp.util;

import com.baomidou.mybatisplus.generator.AutoGenerator;
import com.baomidou.mybatisplus.generator.config.DataSourceConfig;
import com.baomidou.mybatisplus.generator.config.GlobalConfig;
import com.baomidou.mybatisplus.generator.config.PackageConfig;
import com.baomidou.mybatisplus.generator.config.StrategyConfig;

/**
 * 用mybatis-plus根据数据库的表构建项目文件（开发期工具，运行时零加载）。
 *
 * 适配 MyBatis-Plus 3.5.7：构造器改为 builder 模式
 * （new AutoGenerator(dataSource) + new XxxConfig.Builder()），保留原有核心语义。
 */
public class MysqlGenerator {

    public static void generateStart(String[] args) {
        // 数据源配置（3.5.7 构造器要求 url/username/password，dbType 从 JDBC URL 自动推断）
        DataSourceConfig dsc = new DataSourceConfig.Builder(
                "jdbc:mysql://rm-wz903sa454i2h35ik6o.mysql.rds.aliyuncs.com:3306/db_plum?allowMultiQueries=true&useUnicode=true&characterEncoding=utf8&autoReconnect=true&failOverReadOnly=false",
                "root", "Fdds123*").build();

        String oPath = System.getProperty("user.dir");
        // 全局配置：输出目录、不弹窗、作者、Swagger 注解
        GlobalConfig gc = new GlobalConfig.Builder()
                .outputDir(oPath + "/src/main/java")
                .disableOpenDir()
                .author("AEC team")
                .enableSwagger()
                .build();

        // 策略配置：指定表、去表前缀、Lombok 实体（下划线转驼峰为默认）
        StrategyConfig strategy = new StrategyConfig.Builder()
                .addInclude("t_erp_warehouse_shelf", "t_erp_warehouse_shelf_inventory",
                        "t_erp_warehouse_shelf_inventory_opt_pro", "t_erp_warehouse_shelf_inventory_opt_record")
                .addTablePrefix("t_erp_")
                .entityBuilder().enableLombok()
                .build();

        // 包配置
        PackageConfig pc = new PackageConfig.Builder()
                .parent("com.aec.erp.warehouse")
                .controller("controller")
                .service("service")
                .serviceImpl("service.impl")
                .mapper("mapper")
                .entity("pojo.entity")
                .xml("mapper")
                .build();

        // 执行生成
        new AutoGenerator(dsc)
                .global(gc)
                .strategy(strategy)
                .packageInfo(pc)
                .execute();
    }
}
