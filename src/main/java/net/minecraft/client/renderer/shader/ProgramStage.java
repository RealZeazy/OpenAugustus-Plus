package net.minecraft.client.renderer.shader;

public enum ProgramStage {
   NONE(""),
   SHADOW("shadow"),
   GBUFFERS("gbuffers"),
   DEFERRED("deferred"),
   COMPOSITE("composite");

private String name;

   private ProgramStage(String str) {
      this.name = str;
   }

   public String getName() {
      return this.name;
   }
}
