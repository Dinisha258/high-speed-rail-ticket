package com.hsr.ticket;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.transaction.annotation.EnableTransactionManagement;

/**
 * 高铁购票系统启动类。
 *
 * <p>课程设计：软件工程 / 数据库课程设计。
 */
@SpringBootApplication
@EnableTransactionManagement
@EnableScheduling
@MapperScan("com.hsr.ticket.mapper")
public class TicketPlatformApplication {

    public static void main(String[] args) {
        SpringApplication.run(TicketPlatformApplication.class, args);
    }
}