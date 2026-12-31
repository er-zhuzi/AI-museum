package com.museum.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.museum.entity.Comment;
import lombok.Data;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;

public interface CommentMapper extends BaseMapper<Comment> {

    @Data
    class CommentRow {
        private Long id;
        private String exhibitId;
        private String exhibitName;
        private String exhibitImageUrl;
        private Long visitorId;
        private String userName;
        private String content;
        private LocalDateTime createdAt;
    }

    /** 参数为 null 时不按该条件过滤 */
    @Select("""
            <script>
            SELECT c.id, c.exhibit_id, e.name AS exhibit_name, e.image_url AS exhibit_image_url,
                   c.visitor_id, v.name AS user_name, c.content, c.created_at
            FROM comment c
            JOIN visitor v ON v.id = c.visitor_id
            LEFT JOIN exhibit e ON e.id = c.exhibit_id
            <where>
              <if test="exhibitId != null">c.exhibit_id = #{exhibitId}</if>
              <if test="visitorId != null">AND c.visitor_id = #{visitorId}</if>
              <if test="keyword != null">AND (e.name LIKE #{keyword} OR v.name LIKE #{keyword} OR c.content LIKE #{keyword})</if>
            </where>
            ORDER BY c.created_at DESC, c.id DESC
            </script>
            """)
    List<CommentRow> list(String exhibitId, Long visitorId, String keyword);
}
