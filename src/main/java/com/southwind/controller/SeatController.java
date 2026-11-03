package com.southwind.controller;

import com.southwind.common.Result;
import com.southwind.service.SeatService;
import com.southwind.vo.SeatAvailability;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/seats")
public class SeatController {

    private final SeatService seatService;

    public SeatController(SeatService seatService) {
        this.seatService = seatService;
    }

    @GetMapping("/available")
    public Result<List<SeatAvailability>> available(
            @RequestParam(value = "roomId", required = false) Long roomId,
            @RequestParam(value = "bookDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate bookDate,
            @RequestParam(value = "startSlot", required = false) Integer startSlot,
            @RequestParam(value = "endSlot", required = false) Integer endSlot) {
        return Result.ok(seatService.available(roomId, bookDate, startSlot, endSlot));
    }
}
