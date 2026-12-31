package com.museum.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.museum.entity.Wallet;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public interface WalletMapper extends BaseMapper<Wallet> {

    /** amount 为负数时是扣款，余额不足返回 0 */
    @Update("UPDATE wallet SET balance = balance + #{amount}, updated_at = #{now} WHERE id = 1 AND balance + #{amount} >= 0")
    int change(BigDecimal amount, LocalDateTime now);

    @Select("SELECT balance FROM wallet WHERE id = 1")
    BigDecimal balance();
}
