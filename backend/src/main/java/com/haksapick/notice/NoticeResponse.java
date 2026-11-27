package com.haksapick.notice;

import java.util.List;

/**
 * 맞춤 공지 한 건.
 * noticeVersion: 공지 버전(A content_hash). 추천 쪽이 주면 채운다.
 * myFeedback: 현재 사용자의 피드백(helpful·not_relevant). 없으면 null.
 */
public record NoticeResponse(
        String id,
        String title,
        String category,
        String department,
        String publishedAt,
        String sourceUrl,
        String reason,
        List<String> tags,
        String noticeVersion,
        String myFeedback,
        String bucket,
        List<String> checkItems,
        String deadline,
        String originalBucket
) {
    public NoticeResponse(String id,String title,String category,String department,String publishedAt,
            String sourceUrl,String reason,List<String> tags,String noticeVersion,String myFeedback) {
        this(id,title,category,department,publishedAt,sourceUrl,reason,tags,noticeVersion,myFeedback,null,null,null,null);
    }
    public NoticeResponse(String id, String title, String category, String department, String publishedAt,
            String sourceUrl, String reason, List<String> tags) {
        this(id, title, category, department, publishedAt, sourceUrl, reason, tags, null, null);
    }

    public NoticeResponse withMyFeedback(String feedback) {
        return new NoticeResponse(id, title, category, department, publishedAt, sourceUrl, reason, tags,
                noticeVersion, feedback,bucket,checkItems,deadline,originalBucket);
    }
}
