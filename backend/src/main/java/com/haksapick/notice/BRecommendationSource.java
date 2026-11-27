package com.haksapick.notice;

import com.haksapick.chat.RecommendationIntegrationService;
import com.haksapick.chat.RecommendationHandoff.RecommendationCard;
import java.util.*;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

@Component
@Profile("!dev | supabase")
public class BRecommendationSource implements RecommendationSource {
    private final ObjectProvider<RecommendationIntegrationService> services;
    public BRecommendationSource(ObjectProvider<RecommendationIntegrationService> services) { this.services=services; }
    private RecommendationIntegrationService service() { return services.getIfAvailable(); }
    private static NoticeResponse map(RecommendationCard c) {
        return new NoticeResponse(c.id(),c.title(),c.category(),c.department(),c.publishedAt(),c.sourceUrl(),
                c.reason(),c.tags(),c.notice_version(),null,c.bucket(),c.checkItems(),c.deadline(),c.originalBucket());
    }
    private static Optional<Long> id(String id) {
        try { long n=Long.parseLong(id); return n>0?Optional.of(n):Optional.empty(); }
        catch(NumberFormatException ex) { return Optional.empty(); }
    }
    @Override public RecommendationPage current(String owner,int page,int size) {
        var b=service();
        if(b==null)return new RecommendationPage(List.of(),page,size,false,0);
        var result=b.current(owner,page,size);
        return new RecommendationPage(result.items().stream().map(BRecommendationSource::map).toList(),
                result.page(),result.size(),result.hasMore(),result.totalCount());
    }
    @Override public void requestRefresh(String owner) {
        var b=service();
        if(b==null)throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"recommendation_unavailable");
        b.enqueue(owner);
    }
    @Override public Optional<NoticeResponse> currentById(String owner,String noticeId) {
        var b=service();
        return b==null?Optional.empty():id(noticeId).flatMap(n->b.currentById(owner,n)).map(BRecommendationSource::map);
    }
    @Override public Optional<NoticeResponse> noticeById(String owner,String noticeId) {
        var b=service();
        if(b==null)return Optional.empty();
        return id(noticeId).flatMap(n->b.currentById(owner,n).map(BRecommendationSource::map)
            .or(()->b.noticeById(owner,n).map(d->new NoticeResponse(d.id(),d.title(),d.category(),d.department(),
              d.publishedAt(),d.sourceUrl(),null,List.of(),d.noticeVersion(),null))));
    }
}
