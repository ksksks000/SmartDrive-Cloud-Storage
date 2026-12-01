package com.wangpan.controller;

import com.wangpan.common.Result;
import com.wangpan.dto.shares.PublicShareVO;
import com.wangpan.service.ShareService;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/public/shares")
@RequiredArgsConstructor
public class PublicShareController {

    private final ShareService shareService;

    @GetMapping("/{code}")
    public Result<PublicShareVO> info(@PathVariable String code) {
        return Result.success(shareService.getPublicInfo(code));
    }

    @GetMapping("/{code}/download")
    public ResponseEntity<InputStreamResource> download(@PathVariable String code,
                                                        @RequestParam(required = false) String extractCode) {
        return shareService.download(code, extractCode);
    }
}
