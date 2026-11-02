package com.southwind.dto;

import lombok.Data;

import java.time.LocalDate;

@Data
public class CreateReservationRequest {
    private Long userId;
    private Long seatId;
    private LocalDate bookDate;
    private Integer startSlot;
    private Integer endSlot;
}
