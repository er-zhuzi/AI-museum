package com.museum.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.museum.entity.Visitor;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDate;
import java.time.LocalDateTime;

public interface VisitorMapper extends BaseMapper<Visitor> {

    @Update("UPDATE visitor SET points = points + #{delta} WHERE id = #{id} AND points + #{delta} >= 0")
    int addPoints(long id, int delta);

    @Select("SELECT points FROM visitor WHERE id = #{id}")
    int points(long id);

    @Update("UPDATE visitor SET sign_date = #{today} WHERE id = #{id} AND (sign_date IS NULL OR sign_date < #{today})")
    int signIn(long id, LocalDate today);

    @Update("UPDATE visitor SET used_by_id = #{userId}, used_at = #{now} WHERE id = #{ownerId} AND used_by_id IS NULL")
    int useInviteCode(long ownerId, long userId, LocalDateTime now);
}
