package com.aec.common.service.impl;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;

import com.aec.common.service.SystemSchedulerService;

 

@Configuration
// 隔离诊断开关：默认执行（生产行为不变）；诊断时传 -Daec.init.scheduler=false 跳过，
// 避免临时诊断进程 deleteAllTask()+insertTask() 写入生产 Quartz 库(db_quartz)。
@ConditionalOnProperty(name = "aec.init.scheduler", havingValue = "true", matchIfMissing = true)
public class SystemSchedulerInit implements ApplicationRunner {

   @Value("${spring.profiles.active}")
   String profile;
   @Value("${spring.application.name}")
   String server;

   @Autowired
   SystemSchedulerService systemSchedulerService;

   
   public String getProfile() {
	return profile;
   }

 
	public String getServer() {
		return server;
	}
	
 

@Override
   public void run(ApplicationArguments args) throws Exception {
		    systemSchedulerService.refreshTask();
   }
}
 