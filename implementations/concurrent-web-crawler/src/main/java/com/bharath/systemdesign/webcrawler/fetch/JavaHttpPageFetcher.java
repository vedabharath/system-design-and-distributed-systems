package com.bharath.systemdesign.webcrawler.fetch;
import com.bharath.systemdesign.webcrawler.domain.*;
import org.springframework.stereotype.Component;
import java.io.*;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
@Component
public class JavaHttpPageFetcher implements PageFetcher {
    public FetchResult fetch(URI uri,FetchOptions options){long start=System.nanoTime();
        try { HttpClient client=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(options.timeoutSeconds())).followRedirects(options.followRedirects()?HttpClient.Redirect.NORMAL:HttpClient.Redirect.NEVER).build();
            HttpRequest req=HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(options.timeoutSeconds())).header("User-Agent",options.userAgent()).GET().build();
            HttpResponse<InputStream> response=client.send(req,HttpResponse.BodyHandlers.ofInputStream());
            long declared=response.headers().firstValueAsLong("Content-Length").orElse(-1);
            if(declared>options.maxResponseBytes()){response.body().close();return failure(response,CrawlErrorCode.RESPONSE_TOO_LARGE,"Content-Length exceeds configured limit",elapsed(start));}
            byte[] body=readBounded(response.body(),options.maxResponseBytes());
            String type=response.headers().firstValue("Content-Type").orElse(""); int status=response.statusCode();
            CrawlErrorCode code=status>=500?CrawlErrorCode.HTTP_SERVER_ERROR:status>=300?CrawlErrorCode.HTTP_CLIENT_ERROR:null;
            return new FetchResult(response.uri(),status,response.headers().map(),type,body,elapsed(start),code,code==null?null:"HTTP status "+status);
        } catch(HttpTimeoutException e){return error(uri,CrawlErrorCode.HTTP_TIMEOUT,e.getMessage(),start);} catch(ResponseTooLargeException e){return error(uri,CrawlErrorCode.RESPONSE_TOO_LARGE,e.getMessage(),start);}
        catch(InterruptedException e){Thread.currentThread().interrupt();return error(uri,CrawlErrorCode.CANCELLED,"Fetch interrupted",start);} catch(IOException e){return error(uri,CrawlErrorCode.IO_ERROR,e.getMessage(),start);} catch(RuntimeException e){return error(uri,CrawlErrorCode.INTERNAL_ERROR,e.getMessage(),start);}
    }
    private static byte[] readBounded(InputStream in,long max)throws IOException{try(in;ByteArrayOutputStream out=new ByteArrayOutputStream((int)Math.min(max,8192))){byte[] buffer=new byte[8192];long total=0;int n;while((n=in.read(buffer))!=-1){total+=n;if(total>max)throw new ResponseTooLargeException("Streamed response exceeds configured limit");out.write(buffer,0,n);}return out.toByteArray();}}
    private static FetchResult failure(HttpResponse<?> r,CrawlErrorCode c,String m,long ms){return new FetchResult(r.uri(),r.statusCode(),r.headers().map(),r.headers().firstValue("Content-Type").orElse(""),new byte[0],ms,c,m);}
    private static FetchResult error(URI uri,CrawlErrorCode c,String m,long start){return new FetchResult(uri,0,java.util.Map.of(),"",new byte[0],elapsed(start),c,m==null?c.name():m);}
    private static long elapsed(long start){return java.util.concurrent.TimeUnit.NANOSECONDS.toMillis(System.nanoTime()-start);}
    private static class ResponseTooLargeException extends IOException { ResponseTooLargeException(String m){super(m);} }
}
