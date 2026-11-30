package com.trinet.hw.bss.datasetup.service;

import com.trinet.hw.bss.datasetup.dto.UploadResult;
import com.trinet.hw.bss.datasetup.model.UploadTarget;
import org.springframework.web.multipart.MultipartFile;

/** PRD FR-35 — CSV uploads into one target, with a result per row. */
public interface UploadService {

    UploadResult upload(UploadTarget target, Long setupId, MultipartFile file);
}
