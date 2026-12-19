package com.feitai.crm.mapper;

import java.util.List;

import com.feitai.crm.model.position.PositionView;
import org.apache.ibatis.annotations.Param;

public interface PositionMapper {

    List<PositionView> list();

    int insert(
            @Param("positionCode") String positionCode,
            @Param("positionName") String positionName,
            @Param("jobLevel") String jobLevel,
            @Param("sortNo") Integer sortNo,
            @Param("status") Integer status);

    int update(
            @Param("id") Long id,
            @Param("positionCode") String positionCode,
            @Param("positionName") String positionName,
            @Param("jobLevel") String jobLevel,
            @Param("sortNo") Integer sortNo,
            @Param("status") Integer status);

    Integer countAssignments(@Param("id") Long id);

    int softDelete(@Param("id") Long id);

    PositionView findByCode(@Param("positionCode") String positionCode);
}
