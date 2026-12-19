package com.feitai.crm.mapper;

import java.util.List;

import com.feitai.crm.model.organization.OrganizationPath;
import com.feitai.crm.model.organization.OrganizationView;
import org.apache.ibatis.annotations.Param;

public interface OrganizationMapper {

    List<OrganizationView> list();

    OrganizationView find(@Param("id") Long id);

    int insert(
            @Param("parentId") Long parentId,
            @Param("orgCode") String orgCode,
            @Param("orgName") String orgName,
            @Param("orgType") String orgType,
            @Param("leaderEmployeeId") Long leaderEmployeeId,
            @Param("sortNo") Integer sortNo,
            @Param("status") Integer status);

    Long findIdByCode(@Param("orgCode") String orgCode);

    String findTreePath(@Param("id") Long id);

    OrganizationPath findPathAndLevel(@Param("id") Long id);

    int update(
            @Param("id") Long id,
            @Param("parentId") Long parentId,
            @Param("orgCode") String orgCode,
            @Param("orgName") String orgName,
            @Param("orgType") String orgType,
            @Param("leaderEmployeeId") Long leaderEmployeeId,
            @Param("sortNo") Integer sortNo,
            @Param("status") Integer status);

    int updateDescendantPaths(
            @Param("newPath") String newPath,
            @Param("oldPath") String oldPath,
            @Param("delta") int delta,
            @Param("id") Long id);

    Integer countChildren(@Param("id") Long id);

    Integer countAssignments(@Param("id") Long id);

    int softDelete(@Param("id") Long id);

    int updateSelfPath(
            @Param("id") Long id,
            @Param("treePath") String treePath,
            @Param("levelNo") Integer levelNo);

    Integer countParent(@Param("parentId") Long parentId);
}
