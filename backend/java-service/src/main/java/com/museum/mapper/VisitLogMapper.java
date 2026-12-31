package com.museum.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.museum.entity.VisitLog;
import lombok.Data;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;

public interface VisitLogMapper extends BaseMapper<VisitLog> {

    @Data
    class LabelCount {
        private String label;
        private long count;
    }

    @Select("SELECT COUNT(*) FROM visit_log WHERE visited_at >= #{from}")
    long countSince(LocalDateTime from);

    @Select("""
            SELECT h.name AS label, COUNT(l.id) AS count
            FROM hall h
            LEFT JOIN visit_log l ON l.hall_id = h.id AND l.visited_at >= #{from}
            GROUP BY h.id, h.name, h.sort_order
            ORDER BY h.sort_order
            """)
    List<LabelCount> countByHall(LocalDateTime from);

    /** format 是 MySQL 的 DATE_FORMAT 格式串，决定按日、月还是年分组 */
    @Select("""
            SELECT DATE_FORMAT(visited_at, #{format}) AS label, COUNT(*) AS count
            FROM visit_log
            WHERE visited_at >= #{from}
            GROUP BY label
            ORDER BY label
            """)
    List<LabelCount> countByPeriod(String format, LocalDateTime from);
}
