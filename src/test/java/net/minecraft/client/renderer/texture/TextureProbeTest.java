package net.minecraft.client.renderer.texture;

import java.awt.Dimension;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.Properties;
import javax.imageio.ImageIO;
import net.minecraft.client.resources.ResUtils;

public class TextureProbeTest {
    private static final class Input extends ByteArrayInputStream {
        boolean closed;

        Input(byte[] data) {
            super(data);
        }

        @Override
        public synchronized int read(byte[] buffer, int offset, int length) {
            return super.read(buffer, offset, Math.min(3, length));
        }

        @Override
        public void close() throws IOException {
            closed = true;
            super.close();
        }
    }

    private static void check(boolean ok, String label) {
        if (!ok) {
            throw new AssertionError(label);
        }
    }

    private static byte[] png(int width) throws IOException {
        BufferedImage image = new BufferedImage(width, 7, BufferedImage.TYPE_INT_ARGB);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        check(ImageIO.write(image, "png", out), "PNG writer");
        return out.toByteArray();
    }

    private static void sizes() throws IOException {
        TextureMap.SpriteSizes sizes = new TextureMap.SpriteSizes();
        check(sizes.select(20) == 16, "empty");
        int[] widths = {1, 17, 32, 65, 1024, 18, 33, 49, 2, 127};
        int[] expected = new int[widths.length];
        for (int i = 0; i < widths.length; ++i) {
            int width = widths[i];
            byte[] png = png(width);
            try (Input input = new Input(png)) {
                sizes.add(input);
                check(!input.closed && png.length - input.available() == 33, "bounded header, partial reads");
            }
            try (Input input = new Input(png)) {
                Dimension size = TextureUtils.getImageSize(input, "png");
                check(!input.closed && new Dimension(width, 7).equals(size), "ImageIO dimensions");
            }
            try (Input input = new Input(png)) {
                check(new Dimension(width, 7).equals(TextureUtils.getImageSize(input, null)) && !input.closed, "format sniffing");
            }
            int rounded = 16;
            while (rounded < width) {
                rounded *= 2;
            }
            expected[i] = rounded;
        }
        byte[] broken = png(2048);
        sizes.add(new Input(Arrays.copyOf(broken, 31)));
        broken[32] ^= 1;
        sizes.add(new Input(broken));
        sizes.add(new Input(new byte[33]));
        Arrays.sort(expected);
        for (int n = 0; n <= 100; n++) {
            int rank = Math.min(expected.length * n / 100, expected.length - 1);
            check(sizes.select(n) == expected[rank], "percentile " + n);
        }
        check(TextureUtils.getImageSize(new Input(new byte[5]), "png") == null, "truncated image");
    }

    private static void pixels() {
        int[] colors = {0xffff0000, 0xff00ff00, 0xff0000ff, 0xffffffff};
        BufferedImage image = new BufferedImage(2, 2, BufferedImage.TYPE_INT_ARGB);
        image.setRGB(0, 0, 2, 2, colors, 0, 2);
        for (int scale : new int[]{1, 2, 3, 8}) {
            BufferedImage up = TextureUtils.scaleImage(image, 2 * scale);
            for (int y = 0; y < up.getHeight(); ++y) {
                for (int x = 0; x < up.getWidth(); ++x) {
                    check(up.getRGB(x, y) == colors[(y / scale) * 2 + x / scale], "nearest pixel");
                }
            }
        }
        BufferedImage strip = new BufferedImage(16, 1, BufferedImage.TYPE_INT_ARGB);
        check(TextureUtils.scaleImage(strip, 2).getHeight() == 1, "one-row mip");
        BufferedImage half = new BufferedImage(4, 2, BufferedImage.TYPE_INT_ARGB);
        half.setRGB(3, 1, colors[1]);
        BufferedImage full = TextureUtils.fixTextureDimensions("/mob/zombie", half);
        check(full.getHeight() == 4 && full.getRGB(3, 1) == colors[1] && full.getRGB(3, 2) == 0, "legacy resize");
        TextureAtlasSprite sprite = new TextureAtlasSprite("test");
        sprite.setIconWidth(4);
        sprite.setIconHeight(8);
        sprite.setFramesTextureData(Collections.singletonList(new int[][]{colors}));
        TextureUtils.generateCustomMipmaps(sprite, 3);
        int[] base = TextureUtils.getFrameData(sprite, 0, 0);
        check(base.length == 32 && base[0] == colors[0] && base[31] == colors[3], "rectangular base");
        check(TextureUtils.getFrameData(sprite, 0, 3).length == 1, "last mip");
        check(TextureUtils.getFrameData(sprite, 0, -1) == null && TextureUtils.getFrameData(sprite, -1, 0) == null,
                "invalid frame");
    }

    private static void properties() {
        Input valid = new Input("x=1\ny=2\n".getBytes(StandardCharsets.ISO_8859_1));
        Properties properties = ResUtils.readProperties2(valid, "test");
        check("2".equals(properties.getProperty("y")) && valid.closed, "properties closed");
        Input bad = new Input("bad=\\uqqqq\n".getBytes(StandardCharsets.ISO_8859_1));
        check(ResUtils.readProperties2(bad, "test") == null && bad.closed, "isolated malformed escape");
    }

    @org.junit.Test
    public void readsTextureSizesAndMipmaps() throws Exception {
        sizes();
        properties();
        pixels();
        System.out.println("TextureProbeTest OK");
    }
}
