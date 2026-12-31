package com.museum;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
@ConfigurationPropertiesScan
@MapperScan("com.museum.mapper")
public class MuseumApplication {

    public static void main(String[] args) {
        // 中文 Windows 终端按 GBK 显示，日志默认输出 UTF-8 会乱码；直接在终端里运行时改用终端的编码
        var console = System.console();
        if (console != null) System.setProperty("logging.charset.console", console.charset().name());
        SpringApplication.run(MuseumApplication.class, args);
    }
}
