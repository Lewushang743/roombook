package com.southwind.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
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
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
@Slf4j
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
        // 日期是今天，不代表这个时段还没开始。今天的预约要精确到格。
        if (request.getBookDate().equals(LocalDate.now())
                && LocalDateTime.now().isAfter(
                request.getBookDate().atTime(request.getStartSlot(), 0))) {
            throw new BizException(400, "该时段已经开始，无法预约");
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

    /**
     * 只有 BOOKED 能签到或取消。其余五个状态各有各的说法，一个不落。
     * switch 语句不检查是否穷尽枚举，所以最后必须 default 兜底——
     * 少写一个 case 不会报错，会静默走出去被当成合法状态放行。
     */
    private void requireBooked(Reservation reservation) {
        switch (ReservationStatus.valueOf(reservation.getStatus())) {
            case BOOKED:
                return;
            case CANCELLED:
                throw new BizException(409, "该预约已取消");
            case CHECKED_IN:
                throw new BizException(409, "该预约已签到");
            case NO_SHOW:
                throw new BizException(409, "该预约已爽约");
            case COMPLETED:
                throw new BizException(409, "该预约已完成");
            case TEMP_LEFT:
                throw new BizException(409, "该预约已暂离");
            default:
                throw new BizException(500, "该预约状态异常：" + reservation.getStatus());
        }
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
        requireBooked(reservation);
        // 时段一开始就不能取消：座位从那一刻起已经被占住，取消释放不了已经过去的时间，
        // 对别人也没有价值。开始之后只剩两条路——签到，或者等定时任务转 NO_SHOW。
        LocalDateTime startTime = reservation.getBookDate().atTime(reservation.getStartSlot(), 0);
        if (LocalDateTime.now().isAfter(startTime)) {
            throw new BizException(400, "预约时段已开始，无法取消");
        }

        int affected = reservationMapper.update(null,
                new LambdaUpdateWrapper<Reservation>()
                        .eq(Reservation::getId, id)
                        .eq(Reservation::getStatus, ReservationStatus.BOOKED.name())
                        .set(Reservation::getStatus, ReservationStatus.CANCELLED.name())
                        .set(Reservation::getCancelTime, LocalDateTime.now()));
        if (affected == 0) {
            throw new BizException(409, "该预约状态已变化，请刷新后重试");
        }

        slotOccupyMapper.deleteByReservationId(id);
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
        requireBooked(reservation);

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

        int affected = reservationMapper.update(null,
                new LambdaUpdateWrapper<Reservation>()
                        .eq(Reservation::getId, id)
                        .eq(Reservation::getStatus, ReservationStatus.BOOKED.name())
                        .set(Reservation::getStatus, ReservationStatus.CHECKED_IN.name())
                        .set(Reservation::getCheckInTime, now));
        if (affected == 0) {
            throw new BizException(409, "该预约状态已变化，请刷新后重试");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void expireAndComplete() {
        LocalDateTime now = LocalDateTime.now();
        // 只扫 BOOKED / CHECKED_IN 且日期不晚于今天的行：未来日期的预约不可能过期。
        List<Reservation> candidates = reservationMapper.selectList(
                new LambdaQueryWrapper<Reservation>()
                        .in(Reservation::getStatus,
                                ReservationStatus.BOOKED.name(),
                                ReservationStatus.CHECKED_IN.name())
                        .le(Reservation::getBookDate, LocalDate.now()));

        int noShow = 0;
        int completed = 0;
        for (Reservation r : candidates) {
            LocalDateTime startTime = r.getBookDate().atTime(r.getStartSlot(), 0);
            LocalDateTime endTime = r.getBookDate().atTime(r.getEndSlot(), 0);

            if (ReservationStatus.BOOKED.name().equals(r.getStatus())) {
                // 开始后 30 分钟还没签到就是爽约。昨天的记录 startTime 是昨天，这个判断必然成立，
                // 所以不需要单独判日期。
                if (now.isAfter(startTime.plusMinutes(30))) {
                    // 带 where status=BOOKED：防的是任务自己重复执行——多实例部署、上一轮没跑完、
                    // 手动触发补数据。签到和爽约用的是同一个边界（开始 + 30 分钟），签到窗口关上的
                    // 那一刻才是爽约判定的起点，中间没有重叠期，所以这里挡的不是用户。
                    int affected = reservationMapper.update(null,
                            new LambdaUpdateWrapper<Reservation>()
                                    .eq(Reservation::getId, r.getId())
                                    .eq(Reservation::getStatus, ReservationStatus.BOOKED.name())
                                    .set(Reservation::getStatus, ReservationStatus.NO_SHOW.name()));
                    if (affected > 0) {
                        // 爽约意味着座位要让出来，占用行留着这一格永远被别人订不了。
                        slotOccupyMapper.deleteByReservationId(r.getId());
                        noShow++;
                    }
                }
            } else if (ReservationStatus.CHECKED_IN.name().equals(r.getStatus())
                    && now.isAfter(endTime)) {
                // CHECKED_IN 没有单独的"结束"标记，只能按时间判断。
                int affected = reservationMapper.update(null,
                        new LambdaUpdateWrapper<Reservation>()
                                .eq(Reservation::getId, r.getId())
                                .eq(Reservation::getStatus, ReservationStatus.CHECKED_IN.name())
                                .set(Reservation::getStatus, ReservationStatus.COMPLETED.name()));
                if (affected > 0) {
                    // 完成的不删占用：座位确实被用过，删了就查不出这天的这一格归谁。
                    completed++;
                }
            }
        }
        if (noShow > 0 || completed > 0) {
            log.info("[定时任务] 爽约 {} 条，完成 {} 条", noShow, completed);
        }
    }

    @Override
    public List<MyReservation> myReservations(Long userId) {
        if (userId == null) {
            throw new BizException(401, "请先登录");
        }
        List<MyReservation> list = reservationMapper.selectMyReservations(userId);
        LocalDateTime now = LocalDateTime.now();
        for (MyReservation item : list) {
            boolean isBooked = ReservationStatus.BOOKED.name().equals(item.getStatus());
            LocalDateTime startTime = item.getBookDate().atTime(item.getStartSlot(), 0);

            item.setCanCancel(isBooked && now.isBefore(startTime));

            // 这三个条件必须和 checkin() 里的一致，否则会出现"按钮亮着、点了报错"。
            // 改签到窗口（-15 分 / +30 分）时，这里和 checkin() 一起改。
            item.setCanCheckin(isBooked
                    && item.getBookDate().equals(now.toLocalDate())
                    && !now.isBefore(startTime.minusMinutes(15))
                    && !now.isAfter(startTime.plusMinutes(30)));
        }
        return list;
    }

}
