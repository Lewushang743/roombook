package com.southwind.controller;

import com.southwind.common.Result;
import com.southwind.common.SessionUtils;
import com.southwind.dto.CreateReservationRequest;
import com.southwind.service.ReservationService;
import com.southwind.vo.MyReservation;
import com.southwind.vo.ReservationVO;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpSession;
import java.util.List;

@RestController
@RequestMapping("/api/reservations")
public class ReservationController {

    private final ReservationService reservationService;

    ReservationController(ReservationService reservationService) {
        this.reservationService = reservationService;
    }

    @PostMapping
    public Result<ReservationVO> create(@RequestBody CreateReservationRequest request,
                                        HttpSession session) {
        Long userId = SessionUtils.currentUserId(session);
        return Result.ok(reservationService.create(request, userId));
    }

    @DeleteMapping("/{id}")
    public Result<Void> cancel(@PathVariable("id") Long id, HttpSession session) {
        reservationService.cancel(id, SessionUtils.currentUserId(session));
        return Result.ok(null);
    }

    @PostMapping("/{id}/checkin")
    public Result<Void> checkin(@PathVariable("id") Long id, HttpSession session) {
        reservationService.checkin(id, SessionUtils.currentUserId(session));
        return Result.ok(null);
    }

    @GetMapping("/my")
    public Result<List<MyReservation>> myReservations(
            HttpSession session) {
        return Result.ok(reservationService.myReservations(SessionUtils.currentUserId(session)));
    }
}
