package com.feitai.crm.mapper;

import java.util.List;
import java.util.Map;

import org.apache.ibatis.annotations.Param;

public interface PositionMapper {

    List<Map<String, Object>> list();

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

    Map<String, Object> findByCode(@Param("positionCode") String positionCode);
}
