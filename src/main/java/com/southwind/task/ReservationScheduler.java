package com.southwind.task;

import com.southwind.service.ReservationService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 定时任务的入口，只管"什么时候跑"。
 * 业务放在 ReservationService 里：@Transactional 只有被外部调用才生效，
 * 写在同一个类的另一个方法上等于没写。
 */
@Component
public class ReservationScheduler {

    private final ReservationService reservationService;

    public ReservationScheduler(ReservationService reservationService) {
        this.reservationService = reservationService;
    }

    /** 每分钟第 0 秒。签到窗口边界是 30 分钟，分钟级精度够用。 */
    @Scheduled(cron = "0 * * * * *")
    public void expireAndComplete() {
        reservationService.expireAndComplete();
    }
}
