package com.nexus.erp;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableAsync
@EnableScheduling
@MapperScan("com.nexus.erp.**.mapper")
public class NexusErpApplication {

    public static void main(String[] args) {
        SpringApplication.run(NexusErpApplication.class, args);
    }
}
