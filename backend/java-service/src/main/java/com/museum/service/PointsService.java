package com.museum.service;

import com.museum.entity.PointsLog;
import com.museum.mapper.PointsLogMapper;
import com.museum.mapper.VisitorMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class PointsService {

    public static final int REGISTER_REWARD = 10;
    public static final int SIGN_IN_REWARD = 5;
    public static final int INVITE_REWARD = 5;
    public static final int QUESTION_COST = 5;
    public static final int POINTS_PER_YUAN = 500;

    private final VisitorMapper visitorMapper;
    private final PointsLogMapper pointsLogMapper;

    /** 增减积分并记流水。积分不够扣时返回 false */
    @Transactional
    public boolean change(long visitorId, int delta, String reason) {
        if (visitorMapper.addPoints(visitorId, delta) == 0) return false;
        PointsLog log = new PointsLog();
        log.setVisitorId(visitorId);
        log.setDelta(delta);
        log.setReason(reason);
        log.setBalanceAfter(visitorMapper.points(visitorId));
        log.setCreatedAt(LocalDateTime.now());
        pointsLogMapper.insert(log);
        return true;
    }
}
