package net.minecraft.client.resources.download;

public interface HttpListener {
   void finished(HttpRequest httpRequest, HttpResponse httpResponse);

   void failed(HttpRequest httpRequest, Exception e);
}
