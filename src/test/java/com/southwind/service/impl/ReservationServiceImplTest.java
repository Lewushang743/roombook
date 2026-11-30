package com.southwind.service.impl;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import com.southwind.common.BizException;
import com.southwind.dto.CreateReservationRequest;
import com.southwind.entity.Reservation;
import com.southwind.entity.Room;
import com.southwind.entity.Seat;
import com.southwind.entity.SlotOccupy;
import com.southwind.mapper.ReservationMapper;
import com.southwind.mapper.RoomMapper;
import com.southwind.mapper.SeatMapper;
import com.southwind.mapper.SlotOccupyMapper;
import com.southwind.vo.ReservationVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReservationServiceImplTest {

    private static final Long USER_ID = 17L;
    private static final Long RESERVATION_ID = 91L;
    private static final Long SEAT_ID = 42L;
    private static final Long ROOM_ID = 8L;

    @Mock
    private ReservationMapper reservationMapper;
    @Mock
    private SlotOccupyMapper slotOccupyMapper;
    @Mock
    private SeatMapper seatMapper;
    @Mock
    private RoomMapper roomMapper;

    private ReservationServiceImpl service;

    @BeforeEach
    void setUp() {
        MybatisConfiguration configuration = new MybatisConfiguration();
        TableInfoHelper.initTableInfo(
                new MapperBuilderAssistant(configuration, ""), Reservation.class);
        service = new ReservationServiceImpl(
                reservationMapper, slotOccupyMapper, seatMapper, roomMapper);
    }

    @Test
    void createUsesSessionUserAndWritesOneOccupancyRowPerSlot() {
        Seat seat = seat(SEAT_ID, ROOM_ID, 4);
        Room room = room(ROOM_ID, 8, 22);
        when(seatMapper.selectById(SEAT_ID)).thenReturn(seat);
        when(roomMapper.selectById(ROOM_ID)).thenReturn(room);
        doAnswer(invocation -> {
            ((Reservation) invocation.getArgument(0)).setId(RESERVATION_ID);
            return 1;
        }).when(reservationMapper).insert(any(Reservation.class));

        CreateReservationRequest request = request(SEAT_ID, LocalDate.now().plusDays(1), 9, 12);
        ReservationVO result = service.create(request, USER_ID);

        assertEquals(RESERVATION_ID, result.getId());
        assertEquals("BOOKED", result.getStatus());
        assertEquals(4, result.getSeatNo());
        assertEquals("Test room", result.getRoomName());

        ArgumentCaptor<SlotOccupy> occupancies = ArgumentCaptor.forClass(SlotOccupy.class);
        verify(slotOccupyMapper, times(3)).insert(occupancies.capture());
        assertEquals(Arrays.asList(9, 10, 11), Arrays.asList(
                occupancies.getAllValues().get(0).getSlotCode(),
                occupancies.getAllValues().get(1).getSlotCode(),
                occupancies.getAllValues().get(2).getSlotCode()));
        for (SlotOccupy occupancy : occupancies.getAllValues()) {
            assertEquals(USER_ID, occupancy.getUserId());
            assertEquals(SEAT_ID, occupancy.getSeatId());
            assertEquals(RESERVATION_ID, occupancy.getReservationId());
        }
    }

    @Test
    void createRejectsMissingAuthenticatedUserBeforeWriting() {
        BizException exception = assertThrows(BizException.class,
                () -> service.create(request(SEAT_ID, LocalDate.now().plusDays(1), 9, 10), null));

        assertEquals(401, exception.getCode());
        verify(reservationMapper, never()).insert(any(Reservation.class));
        verify(slotOccupyMapper, never()).insert(any(SlotOccupy.class));
    }

    @Test
    void createRejectsInvalidSlotRangeBeforeWriting() {
        BizException exception = assertThrows(BizException.class,
                () -> service.create(request(SEAT_ID, LocalDate.now().plusDays(1), 10, 9), USER_ID));

        assertEquals(400, exception.getCode());
        verify(reservationMapper, never()).insert(any(Reservation.class));
    }

    @Test
    void createRejectsSlotsOutsideRoomOpeningHours() {
        when(seatMapper.selectById(SEAT_ID)).thenReturn(seat(SEAT_ID, ROOM_ID, 4));
        when(roomMapper.selectById(ROOM_ID)).thenReturn(room(ROOM_ID, 8, 22));

        BizException exception = assertThrows(BizException.class,
                () -> service.create(
                        request(SEAT_ID, LocalDate.now().plusDays(1), 7, 9), USER_ID));

        assertEquals(400, exception.getCode());
        verify(reservationMapper, never()).insert(any(Reservation.class));
    }

    @Test
    void cancelRejectsReservationOwnedByAnotherUser() {
        when(reservationMapper.selectById(RESERVATION_ID))
                .thenReturn(reservation(RESERVATION_ID, 999L, "BOOKED",
                        LocalDate.now().plusDays(1), 9, 10));

        BizException exception = assertThrows(BizException.class,
                () -> service.cancel(RESERVATION_ID, USER_ID));

        assertEquals(403, exception.getCode());
        verify(reservationMapper, never()).update(
                isNull(), any(Wrapper.class));
        verify(slotOccupyMapper, never()).deleteByReservationId(anyLong());
    }

    @Test
    void cancelRejectsReservationThatHasAlreadyStarted() {
        when(reservationMapper.selectById(RESERVATION_ID))
                .thenReturn(reservation(RESERVATION_ID, USER_ID, "BOOKED",
                        LocalDate.now().minusDays(1), 9, 10));

        BizException exception = assertThrows(BizException.class,
                () -> service.cancel(RESERVATION_ID, USER_ID));

        assertEquals(400, exception.getCode());
        verify(reservationMapper, never()).update(
                isNull(), any(Wrapper.class));
        verify(slotOccupyMapper, never()).deleteByReservationId(anyLong());
    }

    @Test
    void cancelMovesBookedReservationAndDeletesOccupancy() {
        when(reservationMapper.selectById(RESERVATION_ID))
                .thenReturn(reservation(RESERVATION_ID, USER_ID, "BOOKED",
                        LocalDate.now().plusDays(1), 9, 10));
        when(reservationMapper.update(isNull(), any(Wrapper.class))).thenReturn(1);

        service.cancel(RESERVATION_ID, USER_ID);

        verify(reservationMapper).update(isNull(), any(Wrapper.class));
        verify(slotOccupyMapper).deleteByReservationId(RESERVATION_ID);
    }

    @Test
    void cancelDoesNotDeleteOccupancyWhenStatusChangedBeforeUpdate() {
        when(reservationMapper.selectById(RESERVATION_ID))
                .thenReturn(reservation(RESERVATION_ID, USER_ID, "BOOKED",
                        LocalDate.now().plusDays(1), 9, 10));
        when(reservationMapper.update(isNull(), any(Wrapper.class))).thenReturn(0);

        BizException exception = assertThrows(BizException.class,
                () -> service.cancel(RESERVATION_ID, USER_ID));

        assertEquals(409, exception.getCode());
        verify(slotOccupyMapper, never()).deleteByReservationId(anyLong());
    }

    @Test
    void checkinRejectsReservationOwnedByAnotherUser() {
        when(reservationMapper.selectById(RESERVATION_ID))
                .thenReturn(reservation(RESERVATION_ID, 999L, "BOOKED",
                        LocalDate.now(), 9, 10));

        BizException exception = assertThrows(BizException.class,
                () -> service.checkin(RESERVATION_ID, USER_ID));

        assertEquals(403, exception.getCode());
        verify(reservationMapper, never()).update(
                isNull(), any(Wrapper.class));
    }

    @Test
    void checkinRejectsCancelledReservation() {
        when(reservationMapper.selectById(RESERVATION_ID))
                .thenReturn(reservation(RESERVATION_ID, USER_ID, "CANCELLED",
                        LocalDate.now(), 9, 10));

        BizException exception = assertThrows(BizException.class,
                () -> service.checkin(RESERVATION_ID, USER_ID));

        assertEquals(409, exception.getCode());
        verify(reservationMapper, never()).update(
                isNull(), any(Wrapper.class));
    }

    @Test
    void checkinRejectsReservationForAnotherDate() {
        when(reservationMapper.selectById(RESERVATION_ID))
                .thenReturn(reservation(RESERVATION_ID, USER_ID, "BOOKED",
                        LocalDate.now().plusDays(1), 9, 10));

        BizException exception = assertThrows(BizException.class,
                () -> service.checkin(RESERVATION_ID, USER_ID));

        assertEquals(400, exception.getCode());
        verify(reservationMapper, never()).update(
                isNull(), any(Wrapper.class));
    }

    @Test
    void expireAndCompleteReleasesNoShowOccupancyButKeepsCompletedOccupancy() {
        Reservation noShow = reservation(101L, USER_ID, "BOOKED",
                LocalDate.now().minusDays(2), 9, 10);
        Reservation completed = reservation(102L, USER_ID, "CHECKED_IN",
                LocalDate.now().minusDays(2), 9, 10);
        when(reservationMapper.selectList(any(Wrapper.class)))
                .thenReturn(Arrays.asList(noShow, completed));
        when(reservationMapper.update(isNull(), any(Wrapper.class))).thenReturn(1);

        service.expireAndComplete();

        verify(reservationMapper, times(2)).update(isNull(), any(Wrapper.class));
        verify(slotOccupyMapper).deleteByReservationId(101L);
        verify(slotOccupyMapper, never()).deleteByReservationId(102L);
    }

    @Test
    void myReservationsRejectsMissingAuthenticatedUser() {
        BizException exception = assertThrows(BizException.class,
                () -> service.myReservations(null));

        assertEquals(401, exception.getCode());
        verify(reservationMapper, never()).selectMyReservations(anyLong());
    }

    private static CreateReservationRequest request(
            Long seatId, LocalDate date, int startSlot, int endSlot) {
        CreateReservationRequest request = new CreateReservationRequest();
        request.setSeatId(seatId);
        request.setBookDate(date);
        request.setStartSlot(startSlot);
        request.setEndSlot(endSlot);
        return request;
    }

    private static Reservation reservation(
            Long id, Long userId, String status, LocalDate date, int startSlot, int endSlot) {
        Reservation reservation = new Reservation();
        reservation.setId(id);
        reservation.setUserId(userId);
        reservation.setStatus(status);
        reservation.setBookDate(date);
        reservation.setStartSlot(startSlot);
        reservation.setEndSlot(endSlot);
        return reservation;
    }

    private static Seat seat(Long id, Long roomId, int seatNo) {
        Seat seat = new Seat();
        seat.setId(id);
        seat.setRoomId(roomId);
        seat.setSeatNo(seatNo);
        return seat;
    }

    private static Room room(Long id, int openSlot, int closeSlot) {
        Room room = new Room();
        room.setId(id);
        room.setName("Test room");
        room.setOpenSlot(openSlot);
        room.setCloseSlot(closeSlot);
        return room;
    }
}
