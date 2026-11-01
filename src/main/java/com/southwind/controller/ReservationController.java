package com.southwind.controller;

import com.southwind.common.BizException;
import com.southwind.common.Result;
import com.southwind.entity.Reservation;
import com.southwind.entity.Room;
import com.southwind.entity.Seat;
import com.southwind.entity.SlotOccupy;
import com.southwind.mapper.ReservationMapper;
import com.southwind.mapper.RoomMapper;
import com.southwind.mapper.SeatMapper;
import com.southwind.mapper.SlotOccupyMapper;
import com.southwind.vo.MyReservation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/reservations")
public class ReservationController {
    private final ReservationMapper reservationMapper;
    private final SlotOccupyMapper slotOccupyMapper;
    private final SeatMapper seatMapper;
    private final RoomMapper roomMapper;

    ReservationController(ReservationMapper reservationMapper,
                          SlotOccupyMapper slotOccupyMapper,
                          SeatMapper seatMapper,
                          RoomMapper roomMapper) {
        this.reservationMapper = reservationMapper;
        this.slotOccupyMapper = slotOccupyMapper;
        this.seatMapper = seatMapper;
        this.roomMapper = roomMapper;
    }

    @PostMapping
    @Transactional(rollbackFor = Exception.class)
    public Result<Reservation> create(@RequestBody Reservation reservation){
        reservation.setId(null);

        if (reservation.getUserId() == null) {
            throw new BizException(400, "用户不能为空");
        }
        if (reservation.getSeatId() == null) {
            throw new BizException(400, "座位不能为空");
        }
        if (reservation.getBookDate() == null) {
            throw new BizException(400, "预约日期不能为空");
        }
        if (reservation.getStartSlot() == null || reservation.getEndSlot() == null) {
            throw new BizException(400, "开始和结束时段都不能为空");
        }
        if (reservation.getStartSlot() >= reservation.getEndSlot()) {
            throw new BizException(400, "开始时段必须小于结束时段");
        }
        if (reservation.getBookDate().isBefore(LocalDate.now())) {
            throw new BizException(400, "不能预约已经过去的日期");
        }
        if (reservation.getBookDate().isAfter(LocalDate.now().plusDays(7))) {
            throw new BizException(400, "只能预约未来 7 天内的座位");
        }

        Seat seat = seatMapper.selectById(reservation.getSeatId());
        if (seat == null) {
            throw new BizException(400, "座位不存在");
        }
        Room room = roomMapper.selectById(seat.getRoomId());
        if (room == null) {
            throw new BizException(400, "该座位所属房间不存在");
        }
        if (reservation.getStartSlot() < room.getOpenSlot()
                || reservation.getEndSlot() > room.getCloseSlot()) {
            throw new BizException(400,
                    "该房间开放时段是 " + room.getOpenSlot() + " 点到 " + room.getCloseSlot() + " 点");
        }

        reservation.setStatus("BOOKED");
        reservation.setCreateTime(LocalDateTime.now());
        reservationMapper.insert(reservation);
        for (int i = reservation.getStartSlot(); i < reservation.getEndSlot(); i++) {
            SlotOccupy slotOccupy = new SlotOccupy();
            slotOccupy.setSlotCode(i);
            slotOccupy.setSeatId(reservation.getSeatId());
            slotOccupy.setBookDate(reservation.getBookDate());
            slotOccupy.setReservationId(reservation.getId());
            slotOccupy.setUserId(reservation.getUserId());
            slotOccupyMapper.insert(slotOccupy);
        }
        return Result.ok(reservation);
    }

    @DeleteMapping("/{id}")
    @Transactional(rollbackFor = Exception.class)
    public Result<Void> cancel(@PathVariable("id") Long id){
        Reservation reservation = reservationMapper.selectById(id);
        if (reservation == null) {
            throw new BizException(404,"预约不存在");
        }
        if("CANCELLED".equals(reservation.getStatus())){
            throw new BizException(400,"预约已经取消了");
        }
        slotOccupyMapper.deleteByReservationId(id);
        reservation.setStatus("CANCELLED");
        reservationMapper.updateById(reservation);
        return Result.ok(null);
    }

    @GetMapping("/my")
    public Result<List<MyReservation>> myReservations(
            @RequestParam(value = "userId", required = false) Long userId){
        if (userId == null) {
            throw new BizException(400,"userId 不能为空");
        }
        return Result.ok(reservationMapper.selectMyReservations(userId));
    }
}
