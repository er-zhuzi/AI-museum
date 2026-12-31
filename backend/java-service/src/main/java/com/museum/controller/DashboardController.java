package com.museum.controller;

import com.museum.auth.Auth;
import com.museum.auth.Role;
import com.museum.common.BizException;
import com.museum.common.Items;
import com.museum.mapper.VisitLogMapper;
import com.museum.mapper.VisitLogMapper.LabelCount;
import com.museum.mapper.VisitorMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/** 接口 23–25：数据板 */
@Auth(Role.ADMIN)
@RestController
@RequestMapping("/api/admin/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    private final VisitLogMapper visitLogMapper;
    private final VisitorMapper visitorMapper;

    record Summary(long todayVisits, long monthVisits, long yearVisits, long visitorCount) {
    }

    record Share(String hallName, long count, double percent) {
    }

    record Point(String label, long count) {
    }

    @GetMapping("/summary")
    public Summary summary() {
        LocalDate today = LocalDate.now();
        return new Summary(
                visitLogMapper.countSince(today.atStartOfDay()),
                visitLogMapper.countSince(today.withDayOfMonth(1).atStartOfDay()),
                visitLogMapper.countSince(today.withDayOfYear(1).atStartOfDay()),
                visitorMapper.selectCount(null));
    }

    @GetMapping("/hall-share")
    public Items<Share> hallShare(@RequestParam(defaultValue = "month") String range) {
        LocalDate today = LocalDate.now();
        LocalDate from = switch (range) {
            case "day" -> today;
            case "month" -> today.withDayOfMonth(1);
            case "year" -> today.withDayOfYear(1);
            default -> throw BizException.badRequest("BAD_PARAM", "range 只能是 year、month、day");
        };
        List<LabelCount> rows = visitLogMapper.countByHall(from.atStartOfDay());
        long total = rows.stream().mapToLong(LabelCount::getCount).sum();
        return new Items<>(rows.stream()
                .map(row -> new Share(row.getLabel(), row.getCount(),
                        total == 0 ? 0 : Math.round(row.getCount() * 1000.0 / total) / 10.0))
                .toList());
    }

    @GetMapping("/trend")
    public Items<Point> trend(@RequestParam(defaultValue = "day") String granularity) {
        LocalDate today = LocalDate.now();
        return new Items<>(switch (granularity) {
            case "day" -> {
                LocalDate from = today.minusDays(29);
                Map<String, Long> counts = counts("%Y-%m-%d", from);
                yield IntStream.range(0, 30).mapToObj(from::plusDays)
                        .map(date -> new Point(date.format(DateTimeFormatter.ofPattern("M/d")),
                                counts.getOrDefault(date.toString(), 0L)))
                        .toList();
            }
            case "month" -> {
                YearMonth from = YearMonth.from(today).minusMonths(11);
                Map<String, Long> counts = counts("%Y-%m", from.atDay(1));
                yield IntStream.range(0, 12).mapToObj(from::plusMonths)
                        .map(month -> new Point(month.toString(), counts.getOrDefault(month.toString(), 0L)))
                        .toList();
            }
            case "year" -> visitLogMapper.countByPeriod("%Y", LocalDate.of(2000, 1, 1).atStartOfDay()).stream()
                    .map(row -> new Point(row.getLabel() + "年", row.getCount()))
                    .toList();
            default -> throw BizException.badRequest("BAD_PARAM", "granularity 只能是 day、month、year");
        });
    }

    private Map<String, Long> counts(String format, LocalDate from) {
        return visitLogMapper.countByPeriod(format, from.atStartOfDay()).stream()
                .collect(Collectors.toMap(LabelCount::getLabel, LabelCount::getCount));
    }
}
