package com.museum.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.museum.common.BizException;
import com.museum.config.MuseumProperties;
import com.museum.entity.Visitor;
import com.museum.mapper.VisitorMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

import static com.museum.common.Texts.maskPhone;
import static com.museum.service.PointsService.*;

/** 游客账号与积分规则。扣费、加积分在同一事务里完成 */
@Service
@RequiredArgsConstructor
public class VisitorService {

    private static final List<BigDecimal> RECHARGE_AMOUNTS =
            List.of(new BigDecimal("0.1"), new BigDecimal("0.5"), new BigDecimal("1"));

    private final VisitorMapper visitorMapper;
    private final WalletService walletService;
    private final PointsService pointsService;
    private final MuseumProperties properties;

    public Visitor get(long id) {
        return visitorMapper.selectById(id);
    }

    public Visitor findByPhone(String phone) {
        return visitorMapper.selectOne(Wrappers.<Visitor>lambdaQuery().eq(Visitor::getPhone, phone));
    }

    /** registered 表示本次登录时新注册了账号 */
    public record Login(Visitor visitor, boolean registered) {
    }

    /** 账号不存在时自动注册 */
    @Transactional
    public Login loginOrRegister(String phone) {
        Visitor visitor = findByPhone(phone);
        if (visitor != null) return new Login(visitor, false);

        visitor = new Visitor();
        visitor.setPhone(phone);
        visitor.setName("游客 " + phone.substring(7));
        visitor.setPoints(0);
        visitor.setManager(false);
        visitor.setInviteCode(newInviteCode());
        visitor.setCreatedAt(LocalDateTime.now());
        visitorMapper.insert(visitor);
        // 钱包余额不足时照常注册，但不送积分
        if (walletService.spend("游客注册", maskPhone(phone), properties.prices().register())) {
            pointsService.change(visitor.getId(), REGISTER_REWARD, "注册奖励");
        }
        return new Login(visitorMapper.selectById(visitor.getId()), true);
    }

    /** MU + 6 位随机数。不用手机号生成，分享邀请码时才不会泄露号码 */
    private String newInviteCode() {
        String code;
        do {
            code = "MU%06d".formatted(ThreadLocalRandom.current().nextInt(1_000_000));
        } while (visitorMapper.exists(Wrappers.<Visitor>lambdaQuery().eq(Visitor::getInviteCode, code)));
        return code;
    }

    @Transactional
    public int signIn(long id) {
        if (visitorMapper.signIn(id, LocalDate.now()) == 0) {
            throw BizException.badRequest("ALREADY_SIGNED", "今日已签到");
        }
        // 钱包余额不足时仍记当天签到，但不发积分
        if (walletService.spend("游客签到", maskPhone(get(id).getPhone()), properties.prices().signIn())) {
            pointsService.change(id, SIGN_IN_REWARD, "签到");
        }
        return visitorMapper.points(id);
    }

    @Transactional
    public int redeem(long id, String input) {
        String code = input == null ? "" : input.strip().toUpperCase();
        if (code.isEmpty()) throw BizException.badRequest("INVALID_CODE", "请输入有效邀请码");
        Visitor me = get(id);
        if (code.equals(me.getInviteCode())) throw BizException.badRequest("OWN_CODE", "不能使用自己的邀请码");
        Visitor owner = visitorMapper.selectOne(Wrappers.<Visitor>lambdaQuery().eq(Visitor::getInviteCode, code));
        if (owner == null) throw BizException.badRequest("INVALID_CODE", "邀请码无效");
        if (visitorMapper.useInviteCode(owner.getId(), id, LocalDateTime.now()) == 0) {
            throw BizException.badRequest("CODE_USED", "该邀请码已被他人使用");
        }
        pointsService.change(owner.getId(), INVITE_REWARD, "邀请奖励");
        pointsService.change(id, INVITE_REWARD, "兑换奖励");
        String detail = maskPhone(owner.getPhone()) + " 邀请 " + maskPhone(me.getPhone());
        // 抛异常使整个事务回滚，邀请码保持可用
        if (!walletService.spend("游客邀请", detail, properties.prices().invite())) {
            throw BizException.badRequest("BALANCE_NOT_ENOUGH", "暂时无法兑换，请稍后再试");
        }
        return visitorMapper.points(id);
    }

    /** 游客自己买积分，不经过博物馆钱包 */
    @Transactional
    public int buyPoints(long id, BigDecimal amount) {
        if (RECHARGE_AMOUNTS.stream().noneMatch(item -> item.compareTo(amount) == 0)) {
            throw BizException.badRequest("BAD_PARAM", "充值金额只能是 0.1、0.5 或 1 元");
        }
        pointsService.change(id, amount.multiply(BigDecimal.valueOf(POINTS_PER_YUAN)).intValueExact(), "积分充值");
        return visitorMapper.points(id);
    }

    /** 管理员给游客加积分，从钱包扣相应金额 */
    @Transactional
    public BigDecimal grant(String phone, int points) {
        if (points < 5 || points % 5 != 0) throw BizException.badRequest("BAD_PARAM", "积分不少于 5，且为 5 的整数倍");
        Visitor visitor = findByPhone(phone);
        if (visitor == null) throw BizException.badRequest("NOT_REGISTERED", "该手机号未注册");
        pointsService.change(visitor.getId(), points, "管理员添加");
        BigDecimal cost = BigDecimal.valueOf(points).divide(BigDecimal.valueOf(POINTS_PER_YUAN));
        if (!walletService.spend("添加积分", maskPhone(phone) + " · " + points + " 积分", cost)) {
            throw BizException.badRequest("BALANCE_NOT_ENOUGH", "余额不足");
        }
        return walletService.balance();
    }
}
