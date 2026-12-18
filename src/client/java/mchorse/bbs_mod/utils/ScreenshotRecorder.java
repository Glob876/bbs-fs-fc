package mchorse.bbs_mod.utils;

import com.mojang.blaze3d.platform.GlStateManager;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.utils.resources.Pixels;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

import javax.imageio.ImageIO;
import java.awt.Image;
import java.awt.Toolkit;
import java.awt.datatransfer.Clipboard;
import java.awt.datatransfer.ClipboardOwner;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.Transferable;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.FloatBuffer;
import java.util.Locale;

/**
 * Screenshot recorder
 *
 * This class is responsible for taking a screenshot and saving it in
 * the screenshot's directory
 */
public class ScreenshotRecorder
{
    public File screenshots;

    public boolean take;
    public boolean toBuffer;

    public ScreenshotRecorder(File screenshots)
    {
        this.screenshots = screenshots;
        this.screenshots.mkdirs();
    }

    public File getScreenshots()
    {
        return this.screenshots;
    }

    public void takeScreenshot(File output, Texture texture)
    {
        this.takeScreenshot(output, texture.id, texture.width, texture.height);
    }

    /**
     * Take a screenshot from a texture and save it to designated file
     */
    public void takeScreenshot(File output, int texture, int width, int height)
    {
        FloatBuffer pixelData = BufferUtils.createFloatBuffer(width * height * 4);

        GlStateManager._bindTexture(texture);
        GL11.glGetTexImage(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA, GL11.GL_FLOAT, pixelData);
        pixelData.rewind();

        this.saveScreenshot(pixelData, output, width, height);
    }

    /**
     * Take a screenshot from the screen and save it to designated file
     */
    public void takeScreenshot(File output, int width, int height)
    {
        FloatBuffer pixelData = BufferUtils.createFloatBuffer(width * height * 4);

        GL11.glReadPixels(0, 0, width, height, GL11.GL_RGBA, GL11.GL_FLOAT, pixelData);
        pixelData.rewind();

        this.saveScreenshot(pixelData, output, width, height);
    }

    private void saveScreenshot(FloatBuffer pixelData, File output, int width, int height)
    {
        /* Pixel data must be converted first from floats to 32 bit hex */
        int[] pixels = new int[width * height];

        for (int y = 0; y < height; ++y)
        {
            for (int x = 0; x < width; ++x)
            {
                float r = pixelData.get() * 255;
                float g = pixelData.get() * 255;
                float b = pixelData.get() * 255;
                float a = pixelData.get() * 255;
                int i = ((height - 1) - y) * width + x;

                pixels[i] = ((int) a << 24) + ((int) r << 16) + ((int) g << 8) + (int) b;
            }
        }

        ScreenshotRunner runner = new ScreenshotRunner(width, height, pixels, output);

        new Thread(runner).start();
    }

    /**
     * Supported image formats for screenshot export.
     */
    public enum ImageFormat
    {
        PNG("PNG", "png"),
        JPG("JPG", "jpg"),
        BMP("BMP", "bmp");

        private final String displayName;
        private final String extension;

        ImageFormat(String displayName, String extension)
        {
            this.displayName = displayName;
            this.extension = extension;
        }

        public String getDisplayName()
        {
            return this.displayName;
        }

        public String getExtension()
        {
            return this.extension;
        }

        public static ImageFormat fromFile(File file)
        {
            if (file == null)
            {
                return PNG;
            }

            String name = file.getName().toLowerCase(Locale.ROOT);

            for (ImageFormat format : values())
            {
                if (name.endsWith("." + format.extension))
                {
                    return format;
                }
            }

            if (name.endsWith(".jpeg"))
            {
                return JPG;
            }

            return PNG;
        }
    }

    /**
     * Get screenshot file for a screenshot
     */
    public File getScreenshotFile()
    {
        return this.getScreenshotFile(ImageFormat.PNG);
    }

    /**
     * Get screenshot file for a screenshot in the given format
     */
    public File getScreenshotFile(ImageFormat format)
    {
        ImageFormat resolved = format == null ? ImageFormat.PNG : format;

        return new File(this.screenshots, StringUtils.createTimestampFilename() + "." + resolved.getExtension());
    }

    /**
     * Screenshot runner
     * <p>
     * This dude right here is responsible for saving given RGB data to
     * a PNG file to given designated file.
     */
    public static class ScreenshotRunner implements Runnable, ClipboardOwner
    {
        public int width;
        public int height;

        public int[] data;
        public File destination;

        public ScreenshotRunner(int width, int height, int[] data, File destination)
        {
            this.width = width;
            this.height = height;
            this.data = data;
            this.destination = destination;
        }

        @Override
        public void lostOwnership(Clipboard clipboard, Transferable contents)
        {}

        @Override
        public void run()
        {
            try
            {
                if (this.destination == null)
                {
                    /* Windows only */
                    BufferedImage image = new BufferedImage(this.width, this.height, BufferedImage.TYPE_INT_ARGB);

                    image.setRGB(0, 0, this.width, this.height, this.data, 0, this.width);
                    Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new TransferableImage(image), this);
                }
                else
                {
                    ImageFormat format = ImageFormat.fromFile(this.destination);

                    if (format == ImageFormat.PNG)
                    {
                        Pixels pixels = Pixels.fromIntArray(this.width, this.height, this.data);

                        PNGEncoder.writeToFile(pixels, this.destination);

                        pixels.delete();
                    }
                    else
                    {
                        BufferedImage image = new BufferedImage(this.width, this.height, BufferedImage.TYPE_INT_RGB);

                        image.setRGB(0, 0, this.width, this.height, this.data, 0, this.width);
                        ImageIO.write(image, format.getExtension(), this.destination);
                    }
                }

                UIUtils.playClick();
            }
            catch (IOException e)
            {
                e.printStackTrace();
            }
        }
    }

    public static class TransferableImage implements Transferable
    {
        private Image image;
        private DataFlavor flavor = DataFlavor.imageFlavor;

        public TransferableImage(Image image)
        {
            this.image = image;
        }

        public Object getTransferData(DataFlavor flavor) throws UnsupportedFlavorException
        {
            if (this.flavor.equals(flavor))
            {
                return this.image;
            }

            throw new UnsupportedFlavorException(flavor);
        }

        public DataFlavor[] getTransferDataFlavors()
        {
            return new DataFlavor[]{this.flavor};
        }

        public boolean isDataFlavorSupported(DataFlavor flavor)
        {
            return this.flavor.equals(flavor);
        }
    }
}