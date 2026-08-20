package com.bharath.systemdesign.webcrawler.api.dto;
import java.time.Instant;
import java.util.List;
public record ApiError(Instant timestamp,int status,String error,String message,List<String> details){public ApiError{details=List.copyOf(details);}}
