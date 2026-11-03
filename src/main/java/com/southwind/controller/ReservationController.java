package com.southwind.controller;

import com.southwind.common.Result;
import com.southwind.dto.CreateReservationRequest;
import com.southwind.service.ReservationService;
import com.southwind.vo.MyReservation;
import com.southwind.vo.ReservationVO;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/reservations")
public class ReservationController {

    private final ReservationService reservationService;

    ReservationController(ReservationService reservationService) {
        this.reservationService = reservationService;
    }

    @PostMapping
    public Result<ReservationVO> create(@RequestBody CreateReservationRequest request) {
        return Result.ok(reservationService.create(request));
    }

    @DeleteMapping("/{id}")
    public Result<Void> cancel(@PathVariable("id") Long id) {
        reservationService.cancel(id);
        return Result.ok(null);
    }

    @GetMapping("/my")
    public Result<List<MyReservation>> myReservations(
            @RequestParam(value = "userId", required = false) Long userId) {
        return Result.ok(reservationService.myReservations(userId));
    }
}
