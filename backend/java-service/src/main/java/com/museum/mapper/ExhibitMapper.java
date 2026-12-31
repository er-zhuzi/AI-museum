package com.museum.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.museum.entity.Exhibit;
import lombok.Data;
import org.apache.ibatis.annotations.Select;

import java.util.List;

public interface ExhibitMapper extends BaseMapper<Exhibit> {

    @Data
    class ExhibitRow {
        private String id;
        private String name;
        private String imageUrl;
        private String hallName;
    }

    @Select("""
            SELECT e.id, e.name, e.image_url, h.name AS hall_name
            FROM exhibit e
            JOIN hall h ON h.id = e.hall_id
            WHERE e.name LIKE #{keyword} OR h.name LIKE #{keyword}
            ORDER BY e.created_at DESC
            """)
    List<ExhibitRow> search(String keyword);

    @Select("""
            <script>
            SELECT e.id, e.name, e.image_url, h.name AS hall_name
            FROM exhibit e
            JOIN hall h ON h.id = e.hall_id
            <where>
              <if test="keyword != null">e.name LIKE #{keyword}</if>
              <if test="hallId != null">AND e.hall_id = #{hallId}</if>
            </where>
            ORDER BY e.created_at DESC
            </script>
            """)
    IPage<ExhibitRow> adminPage(IPage<ExhibitRow> page, String keyword, String hallId);
}
