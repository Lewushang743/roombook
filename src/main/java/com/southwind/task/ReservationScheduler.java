package com.southwind.task;

import com.southwind.service.ReservationService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 定时任务的入口，只管"什么时候跑"。
 * 业务放 ReservationService 里，是为了：换触发方式（cron→手动/消息）时不动业务、
 * 手动补数据时能复用同一个方法、以及能不依赖调度机制单独测。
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
