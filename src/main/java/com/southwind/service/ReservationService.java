package com.southwind.service;

import com.southwind.dto.CreateReservationRequest;
import com.southwind.vo.MyReservation;
import com.southwind.vo.ReservationVO;

import java.util.List;

public interface ReservationService {
    ReservationVO create(CreateReservationRequest request, Long userId);

    void cancel(Long id, Long userId);

    void checkin(Long id, Long userId);

    List<MyReservation> myReservations(Long userId);
}
