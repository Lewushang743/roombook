package com.southwind.service;

import com.southwind.vo.SeatAvailability;

import java.time.LocalDate;
import java.util.List;

public interface SeatService {

    List<SeatAvailability> available(Long roomId, LocalDate bookDate, Integer startSlot, Integer endSlot);
}
