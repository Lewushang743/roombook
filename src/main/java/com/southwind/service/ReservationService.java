package com.southwind.service;

import com.southwind.dto.CreateReservationRequest;
import com.southwind.entity.Reservation;
import com.southwind.vo.MyReservation;

import java.util.List;

public interface ReservationService {
    Reservation create(CreateReservationRequest request);

    void cancel(Long id);

    List<MyReservation> myReservations(Long userId);
}
