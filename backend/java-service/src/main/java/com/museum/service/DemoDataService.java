package com.museum.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.support.EncodedResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceUtils;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** 演示数据：数据库为空时写入一次，也用于“重置演示数据” */
@Slf4j
@Service
@RequiredArgsConstructor
public class DemoDataService implements ApplicationRunner {

    private final JdbcTemplate jdbc;
    private final DataSource dataSource;
    private final TransactionTemplate transaction;
    private final PasswordEncoder passwordEncoder;
    private final UploadService uploadService;

    @Override
    public void run(ApplicationArguments args) {
        if (jdbc.queryForObject("SELECT COUNT(*) FROM admin", Integer.class) == 0) reset();
    }

    public void reset() {
        // 引用上传图片的记录会被清掉，先记下地址，重置完再删文件
        List<String> uploads = uploadService.inUse();
        transaction.executeWithoutResult(status -> {
            jdbc.execute("UPDATE hall SET cover_exhibit_id = NULL");
            jdbc.execute("UPDATE visitor SET used_by_id = NULL");
            for (String table : List.of("visit_log", "points_log", "comment", "feedback", "bill", "wallet",
                    "news", "exhibit", "hall", "visitor", "admin")) {
                jdbc.execute("DELETE FROM " + table);
            }
            ScriptUtils.executeSqlScript(DataSourceUtils.getConnection(dataSource),
                    new EncodedResource(new ClassPathResource("db/data.sql"), StandardCharsets.UTF_8));
            jdbc.update("INSERT INTO admin (username, password_hash, created_at) VALUES (?, ?, ?)",
                    "admin", passwordEncoder.encode("123456"), LocalDateTime.now());
            seedVisits();
        });
        uploads.forEach(uploadService::deleteUnused);
        log.info("演示数据已写入");
    }

    /** 模拟 2022 年至今的访问记录，曲线按前端 stats.js 的公式缩小 40 倍 */
    private void seedVisits() {
        Map<Integer, Double> yearFactor = Map.of(2022, 0.9, 2023, 1.3, 2024, 1.52, 2025, 1.43, 2026, 1.65);
        String[] halls = {"h1", "h2", "h3", "h4"};
        double[] share = {0.24, 0.33, 0.23, 0.2};
        Random random = new Random(2026);
        LocalDateTime now = LocalDateTime.now();
        List<Object[]> rows = new ArrayList<>();

        for (LocalDate date = LocalDate.of(2022, 1, 1); !date.isAfter(now.toLocalDate()); date = date.plusDays(1)) {
            long day = date.toEpochDay();
            boolean weekend = date.getDayOfWeek() == DayOfWeek.SATURDAY || date.getDayOfWeek() == DayOfWeek.SUNDAY;
            boolean vacation = List.of(1, 2, 7, 8).contains(date.getMonthValue());
            double value = 900 + (weekend ? 500 : 0) + (vacation ? 300 : 0)
                    + 130 * Math.sin(day * 1.7) + 60 * Math.cos(day * 0.45);
            long count = Math.round(value * yearFactor.getOrDefault(date.getYear(), 1.65) / 40);
            // 今天只生成到当前时刻
            int lastSecond = date.equals(now.toLocalDate()) ? now.toLocalTime().toSecondOfDay() + 1 : 86400;

            for (int i = 0; i < count; i++) {
                double pick = random.nextDouble();
                int hall = 0;
                while (hall < halls.length - 1 && pick > share[hall]) pick -= share[hall++];
                LocalDateTime time = date.atTime(LocalTime.ofSecondOfDay(random.nextInt(lastSecond)));
                rows.add(new Object[]{halls[hall], Timestamp.valueOf(time)});
            }
        }
        jdbc.batchUpdate("INSERT INTO visit_log (hall_id, visited_at) VALUES (?, ?)", rows);
    }
}
