package com.haksapick;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.haksapick.notice.NoticeResponse;
import com.haksapick.notice.RecommendationSource;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.test.context.ActiveProfiles;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Real concurrent HTTP/authentication; recommendation source is a no-charge test double. */
@ActiveProfiles("dev")
@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties=TestDatabase.URL+"concurrent-recommendation-http"+TestDatabase.OPTIONS)
class ConcurrentRecommendationHttpTest {
    @LocalServerPort int port;
    @Autowired JwtEncoder encoder;
    @Autowired ObjectMapper json;
    @MockBean RecommendationSource source;

    @Test void eightSimultaneousUsersCanQueueRequestsAndReadOnlyTheirOwnResults() throws Exception {
        int count=8;
        when(source.current(anyString(),eq(0),eq(30))).thenAnswer(call->{
            String owner=call.getArgument(0);
            var notice=new NoticeResponse("notice-for-"+owner,"합성 공지","학사","예시 학과","2026-12-01",
                    "https://example.edu/notice","합성 추천",List.of());
            return new RecommendationSource.RecommendationPage(List.of(notice),0,30,false,1);
        });
        var ready=new CountDownLatch(count);var start=new CountDownLatch(1);
        var pool=Executors.newFixedThreadPool(count);
        var client=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
        List<Future<Void>> requests=new ArrayList<>();
        try {
            for (int i=0;i<count;i++) {
                String owner="parallel-user-"+i,token=TestTokens.token(encoder,owner,"");
                requests.add(pool.submit(()->{
                    ready.countDown();assertTrue(start.await(10,TimeUnit.SECONDS));
                    var enqueue=HttpRequest.newBuilder(uri("/refresh?owner_id=someone-else"))
                        .header("Authorization","Bearer "+token).timeout(Duration.ofSeconds(15))
                        .POST(HttpRequest.BodyPublishers.noBody()).build();
                    var accepted=client.send(enqueue,HttpResponse.BodyHandlers.ofString());
                    assertEquals(202,accepted.statusCode());
                    assertTrue(json.readTree(accepted.body()).path("data").path("queued").asBoolean());
                    var read=HttpRequest.newBuilder(uri("?owner_id=someone-else"))
                        .header("Authorization","Bearer "+token).timeout(Duration.ofSeconds(15)).GET().build();
                    var result=client.send(read,HttpResponse.BodyHandlers.ofString());
                    assertEquals(200,result.statusCode());
                    assertEquals("notice-for-"+owner,json.readTree(result.body()).path("data").path("items").get(0).path("id").asText());
                    return null;
                }));
            }
            assertTrue(ready.await(10,TimeUnit.SECONDS));start.countDown();
            for(var request:requests)request.get(25,TimeUnit.SECONDS);
            for(int i=0;i<count;i++)verify(source).requestRefresh("parallel-user-"+i);
            verify(source,never()).requestRefresh("someone-else");
        } finally {start.countDown();pool.shutdownNow();}
    }
    private URI uri(String suffix) {return URI.create("http://127.0.0.1:"+port+"/api/tools/haksapick/me/notices"+suffix);}
}
