package com.sjdddd.sojbackend.judge;

import com.sjdddd.sojbackend.judge.codesandbox.Impl.RemoteSandBoxImpl;
import com.sjdddd.sojbackend.judge.codesandbox.model.ExecuteCodeRequest;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import static org.junit.jupiter.api.Assertions.*;

class RemoteSandBoxTest {
 @Test void httpFailuresAreSystemErrors() throws Exception {
  for (int status : new int[]{400,403,500}) {
   HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
   server.createContext("/executeCode", e -> {
    byte[] body="{\"status\":403,\"message\":\"denied\"}".getBytes(StandardCharsets.UTF_8);
    e.sendResponseHeaders(status,body.length); e.getResponseBody().write(body);e.close();
   });server.start();
   try {
    var sandbox=new RemoteSandBoxImpl();
    ReflectionTestUtils.setField(sandbox,"remoteUrl","http://127.0.0.1:"+server.getAddress().getPort()+"/executeCode");
    assertTrue(sandbox.executeCode(ExecuteCodeRequest.builder().language("java").code("x").build()).isSystemError());
   } finally {server.stop(0);}
  }
 }
}
