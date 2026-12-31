package com.museum.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.museum.auth.Auth;
import com.museum.auth.Role;
import com.museum.common.PageResult;
import com.museum.config.MuseumProperties;
import com.museum.entity.Bill;
import com.museum.mapper.BillMapper;
import com.museum.service.PointsService;
import com.museum.service.VisitorService;
import com.museum.service.WalletService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** 接口 37–41：钱包与添加积分 */
@Auth(Role.ADMIN)
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class WalletController {

    private final WalletService walletService;
    private final VisitorService visitorService;
    private final BillMapper billMapper;
    private final MuseumProperties properties;

    record WalletInfo(BigDecimal balance, long allocatablePoints, MuseumProperties.Prices prices) {
    }

    record RechargeRequest(@NotNull(message = "请输入充值金额") @DecimalMin(value = "0.01", message = "最低充值 0.01 元")
                           @DecimalMax(value = "100000", message = "单次最多充值 100000 元")
                           @Digits(integer = 6, fraction = 2, message = "金额最多两位小数") BigDecimal amount,
                           @NotNull(message = "请选择支付方式") @Pattern(regexp = "微信支付", message = "仅支持微信支付") String channel) {
    }

    record Balance(BigDecimal balance) {
    }

    record GrantResult(BigDecimal balance, String name) {
    }

    record BillItem(LocalDateTime occurredAt, String type, String detail, BigDecimal amount, BigDecimal balanceAfter) {
    }

    record GrantRequest(@NotNull(message = "请输入手机号") @Pattern(regexp = "1\\d{10}", message = "请输入正确的手机号") String phone,
                        @NotNull(message = "请输入积分数") Integer points) {
    }

    @GetMapping("/wallet")
    public WalletInfo wallet() {
        BigDecimal balance = walletService.balance();
        long points = balance.multiply(BigDecimal.valueOf(PointsService.POINTS_PER_YUAN))
                .setScale(0, RoundingMode.HALF_UP).longValueExact();
        return new WalletInfo(balance, points, properties.prices());
    }

    // 演示环境不真实扣款，正式接入时应在支付回调确认后再入账
    @PostMapping("/wallet/recharge")
    public Balance recharge(@Valid @RequestBody RechargeRequest request) {
        return new Balance(walletService.deposit("账户充值", request.channel(), request.amount()));
    }

    @GetMapping("/wallet/bills")
    public PageResult<BillItem> bills(@RequestParam(defaultValue = "1") int page,
                                      @RequestParam(defaultValue = "10") int pageSize) {
        var result = billMapper.selectPage(new Page<>(Math.max(page, 1), Math.clamp(pageSize, 1, 100)), newestFirst());
        return new PageResult<>(result.getTotal(), result.getRecords().stream()
                .map(b -> new BillItem(b.getOccurredAt(), b.getType(), b.getDetail(), b.getAmount(), b.getBalanceAfter()))
                .toList());
    }

    @GetMapping("/wallet/bills/export")
    public ResponseEntity<byte[]> export() {
        DateTimeFormatter time = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
        List<Bill> bills = billMapper.selectList(newestFirst());
        String csv = Stream.concat(
                        Stream.of(row("时间", "类型", "说明", "金额（元）", "余额（元）")),
                        bills.stream().map(b -> row(b.getOccurredAt().format(time), b.getType(), safe(b.getDetail()),
                                b.getAmount().toPlainString(), b.getBalanceAfter().toPlainString())))
                .collect(Collectors.joining("\r\n"));
        String filename = "消费记录-" + LocalDate.now() + ".csv";
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(filename, StandardCharsets.UTF_8).build().toString())
                // 开头加 BOM，Excel 打开中文才不会乱码
                .body(("\uFEFF" + csv).getBytes(StandardCharsets.UTF_8));
    }

    @PostMapping("/points/grant")
    public GrantResult grant(@Valid @RequestBody GrantRequest request) {
        BigDecimal balance = visitorService.grant(request.phone(), request.points());
        return new GrantResult(balance, visitorService.findByPhone(request.phone()).getName());
    }

    private static LambdaQueryWrapper<Bill> newestFirst() {
        return Wrappers.<Bill>lambdaQuery().orderByDesc(Bill::getOccurredAt).orderByDesc(Bill::getId);
    }

    // 以这些符号开头的内容会被 Excel 当成公式
    private static String safe(String text) {
        if (text == null) return "";
        return !text.isEmpty() && "=+-@\t\r".indexOf(text.charAt(0)) >= 0 ? "'" + text : text;
    }

    private static String row(String... cells) {
        return Stream.of(cells).map(cell -> '"' + cell.replace("\"", "\"\"") + '"').collect(Collectors.joining(","));
    }
}
