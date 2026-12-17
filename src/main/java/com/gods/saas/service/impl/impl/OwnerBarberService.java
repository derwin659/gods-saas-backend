package com.gods.saas.service.impl.impl;

import com.gods.saas.domain.dto.request.BarberCreateRequest;
import com.gods.saas.domain.dto.request.BarberRestoreRequest;
import com.gods.saas.domain.dto.request.BarberStatusRequest;
import com.gods.saas.domain.dto.request.BarberUpdateRequest;
import com.gods.saas.domain.dto.response.BarberResponse;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface OwnerBarberService {

    List<BarberResponse> listBarbers(Long tenantId, Long branchId, boolean includeInactive);

    BarberResponse createBarber(Long tenantId, BarberCreateRequest request);

    BarberResponse updateBarber(Long tenantId, Long actorUserId, String actorRole, Long barberId, BarberUpdateRequest request);

    BarberResponse updateStatus(Long tenantId, Long barberId, BarberStatusRequest request);

    BarberResponse restoreBarber(Long tenantId, Long actorUserId, String actorRole, Long barberId, BarberRestoreRequest request);

    BarberResponse uploadPhoto(Long tenantId, Long barberId, MultipartFile file);

    BarberResponse deletePhoto(Long tenantId, Long barberId);
}