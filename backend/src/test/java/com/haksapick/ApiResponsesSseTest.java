package com.haksapick;

import com.haksapick.common.ApiResponseAdapter;
import com.haksapick.common.ApiResponses;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.context.request.async.AsyncRequestNotUsableException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ApiResponsesSseTest {
    @Test void committedStreamDoesNotWriteJsonError() throws Exception {
        var adapter=mock(ApiResponseAdapter.class);
        var request=new MockHttpServletRequest("GET","/api/tools/haksapick/me/notifications/events");
        var response=new MockHttpServletResponse();
        response.setContentType(MediaType.TEXT_EVENT_STREAM_VALUE);
        response.flushBuffer();
        var advice=new ApiResponses(adapter);
        assertNull(advice.error(new IllegalStateException("stream closed"),request,response));
        advice.disconnected(new AsyncRequestNotUsableException("stream closed"),response);
        verifyNoInteractions(adapter);
        assertEquals("",response.getContentAsString());
    }

    @Test void uncommittedFailureUsesJsonNotEventStream() {
        var adapter=mock(ApiResponseAdapter.class);
        var request=new MockHttpServletRequest("GET","/api/tools/haksapick/me/notifications/events");
        var response=new MockHttpServletResponse();
        response.setContentType(MediaType.TEXT_EVENT_STREAM_VALUE);
        var body=new Object();
        when(adapter.error("SERVICE_UNAVAILABLE","The service is temporarily unavailable.")).thenReturn(body);
        var result=new ApiResponses(adapter).error(new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE),request,response);
        assertNotNull(result);
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE,result.getStatusCode());
        assertEquals(MediaType.APPLICATION_JSON,result.getHeaders().getContentType());
        assertSame(body,result.getBody());
    }
}
