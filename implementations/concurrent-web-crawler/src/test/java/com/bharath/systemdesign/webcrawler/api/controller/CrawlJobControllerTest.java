package com.bharath.systemdesign.webcrawler.api.controller;
import com.bharath.systemdesign.webcrawler.api.exception.*;
import com.bharath.systemdesign.webcrawler.domain.*;
import com.bharath.systemdesign.webcrawler.service.CrawlerService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import java.time.Instant;
import java.util.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.test.web.servlet.setup.MockMvcBuilders.standaloneSetup;
class CrawlJobControllerTest {
    private final CrawlerService service=mock(CrawlerService.class);private final MockMvc mvc=standaloneSetup(new CrawlJobController(service),new HealthController()).setControllerAdvice(new GlobalExceptionHandler()).build();private final ObjectMapper json=new ObjectMapper();
    @Test void validatesSubmissionBody()throws Exception{mvc.perform(post("/api/v1/crawl-jobs").contentType(MediaType.APPLICATION_JSON).content("{}")) .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("Validation failed"));verifyNoInteractions(service);}
    @Test void returnsUnknownJobAsStructured404()throws Exception{UUID id=UUID.randomUUID();when(service.status(id)).thenThrow(new JobNotFoundException(id));mvc.perform(get("/api/v1/crawl-jobs/{id}",id)).andExpect(status().isNotFound()).andExpect(jsonPath("$.status").value(404));}
    @Test void cancellationReturnsAccepted()throws Exception{UUID id=UUID.randomUUID();when(service.cancel(id)).thenReturn(snapshot(id));mvc.perform(post("/api/v1/crawl-jobs/{id}/cancel",id)).andExpect(status().isAccepted()).andExpect(jsonPath("$.status").value("CANCELLED"));}
    @Test void healthIsUp()throws Exception{mvc.perform(get("/api/v1/health")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("UP"));}
    private CrawlJobSnapshot snapshot(UUID id){return new CrawlJobSnapshot(id,CrawlStatus.CANCELLED,1,0,0,0,0,0,0,0,0,1,Instant.now(),Instant.now(),Instant.now(),true,null,null);}
}
