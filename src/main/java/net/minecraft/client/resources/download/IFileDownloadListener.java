package net.minecraft.client.resources.download;

public interface IFileDownloadListener {
   void fileDownloadFinished(String str, byte[] bytes, Throwable t);
}
