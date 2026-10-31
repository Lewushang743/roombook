package com.southwind.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.southwind.entity.Seat;
import com.southwind.vo.SeatAvailability;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.util.List;

@Mapper
public interface SeatMapper extends BaseMapper<Seat> {
    List<SeatAvailability> selectAvailability(@Param("roomId") Long roomId,
                                              @Param("bookDate") LocalDate bookDate,
                                              @Param("startSlot") Integer startSlot,
                                              @Param("endSlot")  Integer endSlot);
}
