package com.southwind.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.southwind.entity.Reservation;
import com.southwind.vo.MyReservation;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface ReservationMapper extends BaseMapper<Reservation> {

    List<MyReservation> selectMyReservations(@Param("userId") Long userId);
}
