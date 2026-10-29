package com.pyeongtaek.carbon.tree;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;
class TreeStorageControllerTest {
 @Test void completeSnapshotIsReadOnlyCachedAndIncompleteSourceFails() throws Exception {
  var mapper=new ObjectMapper(); var calls=new AtomicInteger();
  var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
  server.createContext("/ips/",x->{
   calls.incrementAndGet();String body;
   if(x.getRequestURI().getPath().contains("/data/")){
    var features=mapper.createArrayNode();for(int i=0;i<37;i++)features.addObject().putObject("properties").put("cd",String.format("41220%03d",i));
    body=mapper.createObjectNode().set("features",features).toString();
   }else{String code=x.getRequestURI().getQuery().split("stdgCd=")[1];body="[{\"stdgCd\":\""+code+"  \",\"cbnStrgat\":null,\"biotopArea\":100}]";}
   byte[] bytes=body.getBytes(StandardCharsets.UTF_8);x.sendResponseHeaders(200,bytes.length);x.getResponseBody().write(bytes);x.close();
  });server.start();
  try{
   var controller=new TreeStorageController(mapper,"http://127.0.0.1:"+server.getAddress().getPort()+"/ips");
   assertEquals(37,controller.get().path("rows").size());assertEquals(38,calls.get());
   assertEquals(37,controller.get().path("rows").size());assertEquals(38,calls.get());
  }finally{server.stop(0);}
  var bad=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
  bad.createContext("/",x->{byte[] b="{\"features\":[]}".getBytes();x.sendResponseHeaders(200,b.length);x.getResponseBody().write(b);x.close();});bad.start();
  try{assertThrows(ResponseStatusException.class,()->new TreeStorageController(mapper,"http://127.0.0.1:"+bad.getAddress().getPort()).get());}finally{bad.stop(0);}
 }
 @Test void liveSourceContract() {
  org.junit.jupiter.api.Assumptions.assumeTrue("true".equals(System.getenv("TREE_STORAGE_LIVE_TEST")));
  var data=new TreeStorageController(new ObjectMapper(),"http://127.0.0.1:18090/ips").get();
  assertEquals(37,data.path("boundaries").path("features").size());
  assertTrue(data.path("rows").size()>37);
 }
}
