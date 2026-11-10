package com.southwind.service;

import com.southwind.dto.CreateReservationRequest;
import com.southwind.vo.MyReservation;
import com.southwind.vo.ReservationVO;

import java.util.List;

public interface ReservationService {
    ReservationVO create(CreateReservationRequest request, Long userId);

    void cancel(Long id, Long userId);

    void checkin(Long id, Long userId);

    /** 定时任务用：把已开始的未签到预约转 NO_SHOW，把已结束的签到预约转 COMPLETED。 */
    void expireAndComplete();

    List<MyReservation> myReservations(Long userId);
}
