package com.haksapick.chat;

import com.haksapick.auth.CurrentUser;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class RecommendationProgressController {
    private final CurrentUser user;
    private final ObjectProvider<RecommendationProgressService> services;
    public RecommendationProgressController(CurrentUser user,ObjectProvider<RecommendationProgressService> services) {
        this.user=user;this.services=services;
    }
    @GetMapping("/api/tools/haksapick/me/notices/status")
    public ResponseEntity<RecommendationProgress> status() {
        String owner=user.getId();
        var service=services.getIfAvailable();
        var progress=service==null?new RecommendationProgress("blocked","worker_unavailable",0,0,0,null):service.read(owner);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(progress);
    }
}
