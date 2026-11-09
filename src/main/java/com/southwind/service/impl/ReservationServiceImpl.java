package com.southwind.service.impl;

import com.southwind.common.BizException;
import com.southwind.common.ReservationStatus;
import com.southwind.dto.CreateReservationRequest;
import com.southwind.entity.Reservation;
import com.southwind.entity.Room;
import com.southwind.entity.Seat;
import com.southwind.entity.SlotOccupy;
import com.southwind.mapper.ReservationMapper;
import com.southwind.mapper.RoomMapper;
import com.southwind.mapper.SeatMapper;
import com.southwind.mapper.SlotOccupyMapper;
import com.southwind.service.ReservationService;
import com.southwind.vo.MyReservation;
import com.southwind.vo.ReservationVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class ReservationServiceImpl implements ReservationService {

    private final ReservationMapper reservationMapper;
    private final SlotOccupyMapper slotOccupyMapper;
    private final SeatMapper seatMapper;
    private final RoomMapper roomMapper;

    public ReservationServiceImpl(ReservationMapper reservationMapper,
                                  SlotOccupyMapper slotOccupyMapper,
                                  SeatMapper seatMapper,
                                  RoomMapper roomMapper) {
        this.reservationMapper = reservationMapper;
        this.slotOccupyMapper = slotOccupyMapper;
        this.seatMapper = seatMapper;
        this.roomMapper = roomMapper;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ReservationVO create(CreateReservationRequest request, Long userId) {
        if (userId == null) {
            throw new BizException(401, "请先登录");
        }
        if (request.getSeatId() == null) {
            throw new BizException(400, "座位不能为空");
        }
        if (request.getBookDate() == null) {
            throw new BizException(400, "预约日期不能为空");
        }
        if (request.getStartSlot() == null || request.getEndSlot() == null) {
            throw new BizException(400, "开始和结束时段都不能为空");
        }
        if (request.getStartSlot() >= request.getEndSlot()) {
            throw new BizException(400, "开始时段必须小于结束时段");
        }
        if (request.getBookDate().isBefore(LocalDate.now())) {
            throw new BizException(400, "不能预约已经过去的日期");
        }
        if (request.getBookDate().isAfter(LocalDate.now().plusDays(7))) {
            throw new BizException(400, "只能预约未来 7 天内的座位");
        }

        // 这两次查询不是为了校验，是为了给返回的 VO 填 seatNo 和 roomName；
        // 顺带挡掉不存在的数据，成本只有一行 if。
        Seat seat = seatMapper.selectById(request.getSeatId());
        if (seat == null) {
            throw new BizException(400, "座位不存在");
        }
        Room room = roomMapper.selectById(seat.getRoomId());
        if (room == null) {
            throw new BizException(400, "该座位所属房间不存在");
        }
        if (request.getStartSlot() < room.getOpenSlot()
                || request.getEndSlot() > room.getCloseSlot()) {
            throw new BizException(400,
                    "该房间开放时段是 " + room.getOpenSlot() + " 点到 " + room.getCloseSlot() + " 点");
        }

        Reservation reservation = new Reservation();
        reservation.setUserId(userId);
        reservation.setSeatId(request.getSeatId());
        reservation.setBookDate(request.getBookDate());
        reservation.setStartSlot(request.getStartSlot());
        reservation.setEndSlot(request.getEndSlot());
        reservation.setStatus(ReservationStatus.BOOKED.name());
        reservation.setCreateTime(LocalDateTime.now());
        reservationMapper.insert(reservation);

        for (int i = request.getStartSlot(); i < request.getEndSlot(); i++) {
            SlotOccupy slotOccupy = new SlotOccupy();
            slotOccupy.setSlotCode(i);
            slotOccupy.setSeatId(request.getSeatId());
            slotOccupy.setBookDate(request.getBookDate());
            slotOccupy.setReservationId(reservation.getId());
            slotOccupy.setUserId(userId);
            slotOccupyMapper.insert(slotOccupy);
        }

        return toVO(reservation, seat, room);
    }

    private ReservationVO toVO(Reservation reservation, Seat seat, Room room) {
        ReservationVO vo = new ReservationVO();
        vo.setId(reservation.getId());
        vo.setSeatId(reservation.getSeatId());
        vo.setSeatNo(seat.getSeatNo());
        vo.setRoomName(room.getName());
        vo.setBookDate(reservation.getBookDate());
        vo.setStartSlot(reservation.getStartSlot());
        vo.setEndSlot(reservation.getEndSlot());
        vo.setStatus(reservation.getStatus());
        vo.setCreateTime(reservation.getCreateTime());
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancel(Long id, Long userId) {
        Reservation reservation = reservationMapper.selectById(id);
        if (reservation == null) {
            throw new BizException(404, "预约不存在");
        }
        if (!reservation.getUserId().equals(userId)) {
            throw new BizException(403, "无权操作别人的预约");
        }
        if (ReservationStatus.CANCELLED.name().equals(reservation.getStatus())) {
            throw new BizException(400, "预约已经取消了");
        }
        if (!ReservationStatus.BOOKED.name().equals(reservation.getStatus())) {
            throw new BizException(400, "只有未签到的预约可以取消");
        }

        slotOccupyMapper.deleteByReservationId(id);

        reservation.setStatus(ReservationStatus.CANCELLED.name());
        reservation.setCancelTime(LocalDateTime.now());
        reservationMapper.updateById(reservation);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void checkin(Long id, Long userId) {
        Reservation reservation = reservationMapper.selectById(id);
        if (reservation == null) {
            throw new BizException(404, "预约不存在");
        }
        if (!reservation.getUserId().equals(userId)) {
            throw new BizException(403, "无权操作别人的预约");
        }
        if (ReservationStatus.CANCELLED.name().equals(reservation.getStatus())) {
            throw new BizException(409, "该预约已取消");
        }
        if (ReservationStatus.CHECKED_IN.name().equals(reservation.getStatus())) {
            throw new BizException(409, "该预约已签到");
        }

        if (!reservation.getBookDate().equals(LocalDate.now())) {
            throw new BizException(400, "只能签到当天的预约");
        }

        LocalDateTime startTime = reservation.getBookDate().atTime(reservation.getStartSlot(), 0);
        LocalDateTime now = LocalDateTime.now();

        if (now.isBefore(startTime.minusMinutes(15))) {
            throw new BizException(400, "还没到签到时间，签到开放时间为预约开始前 15 分钟");
        }
        if (now.isAfter(startTime.plusMinutes(30))) {
            throw new BizException(400, "已超过签到时间，该预约将被记为爽约");
        }

        reservation.setStatus(ReservationStatus.CHECKED_IN.name());
        reservation.setCheckInTime(now);
        reservationMapper.updateById(reservation);
    }

    @Override
    public List<MyReservation> myReservations(Long userId) {
        if (userId == null) {
            throw new BizException(401, "请先登录");
        }
        return reservationMapper.selectMyReservations(userId);
    }
}
