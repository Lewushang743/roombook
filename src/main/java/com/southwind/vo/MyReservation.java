package com.southwind.vo;

import lombok.Data;

import java.time.LocalDate;

@Data
public class MyReservation {
    private Long id;
    private String roomName;
    private Integer seatNo;
    private LocalDate bookDate;
    private Integer startSlot;
    private Integer endSlot;
    private String status;
}
