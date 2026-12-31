package com.museum.service;

import com.museum.entity.Bill;
import com.museum.mapper.BillMapper;
import com.museum.mapper.WalletMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 博物馆钱包，每次变动记一条账单 */
@Service
@RequiredArgsConstructor
public class WalletService {

    private final WalletMapper walletMapper;
    private final BillMapper billMapper;

    public BigDecimal balance() {
        return walletMapper.balance();
    }

    /** 余额不足返回 false，不记账 */
    @Transactional
    public boolean spend(String type, String detail, BigDecimal amount) {
        return change(type, detail, amount.negate());
    }

    @Transactional
    public BigDecimal deposit(String type, String detail, BigDecimal amount) {
        change(type, detail, amount);
        return balance();
    }

    private boolean change(String type, String detail, BigDecimal amount) {
        LocalDateTime now = LocalDateTime.now();
        if (walletMapper.change(amount, now) == 0) return false;
        Bill bill = new Bill();
        bill.setOccurredAt(now);
        bill.setType(type);
        bill.setDetail(detail);
        bill.setAmount(amount);
        bill.setBalanceAfter(balance());
        billMapper.insert(bill);
        return true;
    }
}
