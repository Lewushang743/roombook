package com.southwind.vo;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
public class MyReservation {
    private Long id;
    private String roomName;
    private Integer seatNo;
    private LocalDate bookDate;
    private Integer startSlot;
    private Integer endSlot;
    private String status;
    private LocalDateTime checkInTime;
}
