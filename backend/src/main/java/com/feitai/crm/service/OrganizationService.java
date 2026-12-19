package com.feitai.crm.service;

import java.util.List;
import java.util.Map;

import com.feitai.crm.common.ApiException;
import com.feitai.crm.dto.ApiDtos;
import com.feitai.crm.mapper.OrganizationMapper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrganizationService {

    private final OrganizationMapper organizationMapper;

    public OrganizationService(OrganizationMapper organizationMapper) {
        this.organizationMapper = organizationMapper;
    }

    public List<Map<String, Object>> list() {
        return organizationMapper.list();
    }

    @Transactional
    public Map<String, Object> create(ApiDtos.OrgUnitRequest request) {
        validateParent(request.parentId);
        organizationMapper.insert(
                request.parentId == null ? 0L : request.parentId,
                request.orgCode.trim(),
                request.orgName.trim(),
                request.orgType,
                request.leaderEmployeeId,
                request.sortNo == null ? 0 : request.sortNo,
                request.status == null ? 1 : request.status);
        Long id = organizationMapper.findIdByCode(request.orgCode.trim());
        refreshSelfPath(id, request.parentId);
        return get(id);
    }

    @Transactional
    public Map<String, Object> update(Long id, ApiDtos.OrgUnitRequest request) {
        Map<String, Object> current = get(id);
        long newParentId = request.parentId == null ? 0L : request.parentId;
        if (newParentId == id) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "组织不能设置自己为上级");
        }
        validateParent(newParentId);
        String oldPath = String.valueOf(current.get("treePath"));
        if (newParentId > 0) {
            String parentPath = organizationMapper.findTreePath(newParentId);
            if (parentPath != null && parentPath.startsWith(oldPath)) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "不能将组织移动到自己的下级组织中");
            }
        }

        organizationMapper.update(
                id,
                newParentId,
                request.orgCode.trim(),
                request.orgName.trim(),
                request.orgType,
                request.leaderEmployeeId,
                request.sortNo == null ? 0 : request.sortNo,
                request.status == null ? 1 : request.status);
        refreshSelfPath(id, newParentId);
        Map<String, Object> updated = get(id);
        String newPath = String.valueOf(updated.get("treePath"));

        if (!newPath.equals(oldPath)) {
            Integer oldLevel = ((Number) current.get("levelNo")).intValue();
            Integer newLevel = ((Number) updated.get("levelNo")).intValue();
            int delta = newLevel - oldLevel;
            organizationMapper.updateDescendantPaths(
                    newPath,
                    oldPath,
                    delta,
                    id);
        }
        return get(id);
    }

    @Transactional
    public void delete(Long id) {
        get(id);
        Integer children = organizationMapper.countChildren(id);
        if (children != null && children > 0) {
            throw new ApiException(HttpStatus.CONFLICT, "该组织存在下级组织，不能删除");
        }
        Integer assignments = organizationMapper.countAssignments(id);
        if (assignments != null && assignments > 0) {
            throw new ApiException(HttpStatus.CONFLICT, "该组织仍有关联员工，不能删除");
        }
        organizationMapper.softDelete(id);
    }

    private Map<String, Object> get(Long id) {
        Map<String, Object> row = organizationMapper.find(id);
        if (row == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "组织不存在");
        }
        return row;
    }

    private void refreshSelfPath(Long id, Long parentId) {
        String prefix = "/";
        int level = 1;
        if (parentId != null && parentId > 0) {
            Map<String, Object> parent = organizationMapper.findPathAndLevel(parentId);
            if (parent == null) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "上级组织不存在");
            }
            prefix = String.valueOf(parent.get("treePath"));
            level = ((Number) parent.get("levelNo")).intValue() + 1;
        }
        organizationMapper.updateSelfPath(id, prefix + id + "/", level);
    }

    private void validateParent(Long parentId) {
        if (parentId != null && parentId > 0) {
            Integer count = organizationMapper.countParent(parentId);
            if (count == null || count == 0) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "上级组织不存在");
            }
        }
    }
}

