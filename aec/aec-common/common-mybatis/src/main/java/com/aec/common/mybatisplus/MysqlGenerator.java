package com.aec.common.mybatisplus;

import com.baomidou.mybatisplus.generator.AutoGenerator;
import com.baomidou.mybatisplus.generator.config.DataSourceConfig;
import com.baomidou.mybatisplus.generator.config.GlobalConfig;
import com.baomidou.mybatisplus.generator.config.PackageConfig;
import com.baomidou.mybatisplus.generator.config.StrategyConfig;
/**
 * 用mybatis-plus根据数据库的表构建项目文件
 * @author admin
 *
 */
public class MysqlGenerator {
 
 
	 public static void autoGenerator(String table,String pkg) {
		 MysqlGenerator.autoGenerator(table, pkg, "t_");
	    }
	 
    public static void autoGenerator(String table,String pkg,String tablePrefix) {

        //得到当前项目的路径
        String oPath = System.getProperty("user.dir");

        // 数据源配置（3.5.7 构造器要求 url/username/password；dbType 由 JDBC URL 自动推断）
        DataSourceConfig dsc = new DataSourceConfig.Builder(
                "jdbc:mysql://192.168.0.252:3306/db_plum?zeroDateTimeBehavior=convertToNull&useUnicode=true&characterEncoding=UTF-8&serverTimezone=Asia/Shanghai&autoReconnect=true",
                "root", "123456")
                .build();

        //全局配置：输出根目录、不弹窗、作者、Swagger 注解
        GlobalConfig gc = new GlobalConfig.Builder()
                .outputDir(oPath + "/src/main/java")
                .disableOpenDir()
                .author("AEC team")
                .enableSwagger()
                .build();

        // 策略配置：指定表、去表前缀、下划线转驼峰(默认)、Lombok 实体
        StrategyConfig strategy = new StrategyConfig.Builder()
                .addInclude(table)
                .addTablePrefix(tablePrefix)
                .build();
        strategy.entityBuilder().enableLombok();

        // 包配置
        PackageConfig pc = new PackageConfig.Builder()
                .parent(pkg)
                .controller("controller")
                .service("service")
                .serviceImpl("service.impl")
                .mapper("mapper")
                .entity("pojo.entity")
                .xml("mapper")
                .build();

        // 3.5.7 构造器以 DataSourceConfig 为入参，链式装配后执行
        new AutoGenerator(dsc)
                .global(gc)
                .strategy(strategy)
                .packageInfo(pc)
                .execute();
    }
 
}
